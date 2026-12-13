package com.isoftstone.dispatch.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.api.ResultCode;
import com.isoftstone.common.domain.Statuses;
import com.isoftstone.common.dto.PageResult;
import com.isoftstone.common.dto.billing.BillingChargeRequest;
import com.isoftstone.common.dto.billing.BillingChargeView;
import com.isoftstone.common.dto.container.ContainerCheckRequest;
import com.isoftstone.common.dto.container.ContainerCheckResponse;
import com.isoftstone.common.dto.container.ContainerStats;
import com.isoftstone.common.dto.container.ContainerView;
import com.isoftstone.common.dto.customs.CustomsCheckRequest;
import com.isoftstone.common.dto.customs.CustomsCheckResponse;
import com.isoftstone.common.dto.dispatch.DashboardSummary;
import com.isoftstone.common.dto.dispatch.DispatchOrderView;
import com.isoftstone.common.dto.dispatch.DispatchRequest;
import com.isoftstone.common.dto.dispatch.DispatchResult;
import com.isoftstone.common.dto.dispatch.DispatchStats;
import com.isoftstone.common.dto.driver.DriverCheckResponse;
import com.isoftstone.common.dto.driver.DriverStats;
import com.isoftstone.common.dto.driver.DriverView;
import com.isoftstone.common.exception.BizException;
import com.isoftstone.dispatch.client.AuditClient;
import com.isoftstone.dispatch.client.AuditRecorder;
import com.isoftstone.dispatch.client.ContainerClient;
import com.isoftstone.dispatch.client.BillingClient;
import com.isoftstone.dispatch.client.CustomsClient;
import com.isoftstone.dispatch.client.DriverClient;
import com.isoftstone.dispatch.client.NotificationClient;
import com.isoftstone.dispatch.client.NotificationRecorder;
import com.isoftstone.dispatch.client.RemoteResults;
import com.isoftstone.dispatch.config.CheckFlags;
import com.isoftstone.dispatch.config.DispatchRuntimeConfig;
import com.isoftstone.dispatch.config.InstanceInfo;
import com.isoftstone.dispatch.domain.DispatchOrder;
import com.isoftstone.dispatch.governance.ChaosState;
import com.isoftstone.dispatch.mapper.DispatchOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class DispatchService {

    private static final DateTimeFormatter ORDER_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final AtomicInteger SEQUENCE = new AtomicInteger(1000);

    private final DispatchOrderMapper orderMapper;
    private final ContainerClient containerClient;
    private final DriverClient driverClient;
    private final BillingClient billingClient;
    private final CustomsClient customsClient;
    private final DispatchRuntimeConfig runtimeConfig;
    private final CheckFlags checkFlags;
    private final InstanceInfo instanceInfo;
    private final ChaosState chaosState;
    private final AuditRecorder auditRecorder;
    private final AuditClient auditClient;
    private final NotificationRecorder notificationRecorder;
    private final NotificationClient notificationClient;

    /**
     * The core closed loop:
     * 1) customs status and yard clearance via Feign (blocking)
     * 2) driver eligibility via Feign
     * 3) container eligibility via Feign
     * 4) atomic capacity claim + container gate-out
     * 5) local order persistence and aggregated response
     * If step 4 partially fails, remote state is compensated before rethrowing.
     */
    public DispatchResult create(DispatchRequest request, String createdBy) {
        long start = System.currentTimeMillis();
        if (chaosState.isEnabled() && chaosState.isBeforeClaim()) {
            throw new IllegalStateException(chaosState.getReason());
        }
        String containerNo = normalize(request.getContainerNo());
        String driverCode = normalize(request.getDriverCode());

        CustomsCheckResponse customsCheck = null;
        if (checkFlags.isCustomsEnabled()) {
            CustomsCheckRequest customsRequest = CustomsCheckRequest.builder()
                    .requiredClearance(request.getRequiredClearance())
                    .destination(request.getDestination())
                    .build();
            try {
                customsCheck = RemoteResults.unwrap(
                        customsClient.check(containerNo, customsRequest), "yard-customs-service");
            } catch (BizException ex) {
                throw ex;
            } catch (Exception ex) {
                throw BizException.unavailable("Customs check failed: " + ex.getMessage());
            }
            if (!customsCheck.isAllowed()) {
                throw businessRejection("Customs eligibility failed",
                        customsCheck.getReasonCode(), customsCheck.getReason());
            }
        }

        DriverCheckResponse driverCheck = RemoteResults.unwrap(
                driverClient.check(driverCode), "yard-driver-service");
        if (!driverCheck.isAllowed()) {
            throw businessRejection("Driver eligibility failed", driverCheck.getReasonCode(), driverCheck.getReason());
        }

        ContainerCheckRequest checkRequest = ContainerCheckRequest.builder()
                .requiredClearance(request.getRequiredClearance())
                .destination(request.getDestination())
                .build();
        ContainerCheckResponse containerCheck = RemoteResults.unwrap(
                containerClient.check(containerNo, checkRequest), "yard-container-service");
        if (!containerCheck.isAllowed()) {
            throw businessRejection("Container eligibility failed", containerCheck.getReasonCode(), containerCheck.getReason());
        }

        DriverView assignedDriver;
        try {
            assignedDriver = RemoteResults.unwrap(driverClient.assign(driverCode), "yard-driver-service");
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            throw BizException.unavailable("Unable to claim driver capacity: " + ex.getMessage());
        }

        if (chaosState.isEnabled() && chaosState.isAfterDriverClaim()) {
            safeReleaseDriver(driverCode, "injected failure after driver claim");
            throw BizException.unavailable(
                    "Simulated mid-flow failure after driver claim: " + chaosState.getReason());
        }

        ContainerView dispatchedContainer = null;
        try {
            dispatchedContainer = RemoteResults.unwrap(containerClient.dispatch(containerNo), "yard-container-service");
        } catch (RuntimeException ex) {
            safeReleaseDriver(driverCode, "container gate-out failed");
            throw ex;
        }

        DispatchOrder order = buildOrder(request, createdBy, driverCode, containerNo,
                assignedDriver, containerCheck);

        BillingChargeView billingCharge;
        try {
            BillingChargeRequest billingRequest = BillingChargeRequest.builder()
                    .orderNo(order.getOrderNo())
                    .containerNo(containerNo)
                    .driverCode(driverCode)
                    .distanceKm(order.getDistanceKm())
                    .weightKg(containerCheck.getContainer() == null
                            ? null : containerCheck.getContainer().getWeightKg())
                    .priority(order.getPriority())
                    .build();
            billingCharge = RemoteResults.unwrap(billingClient.charge(billingRequest), "yard-billing-service");
        } catch (RuntimeException ex) {
            safeReleaseContainer(containerNo, "billing charge failed");
            safeReleaseDriver(driverCode, "billing charge failed");
            if (ex instanceof BizException biz) {
                throw biz;
            }
            throw BizException.unavailable("Billing check failed: " + ex.getMessage());
        }

        try {
            orderMapper.insert(order);
            long elapsed = System.currentTimeMillis() - start;
            log.info("Dispatch {} confirmed: container {} (port {}) + driver {} (port {}), billing {} (port {}), dispatchPort={}, elapsed={}ms",
                    order.getOrderNo(), containerNo, containerCheck.getInstancePort(),
                    driverCode, driverCheck.getInstancePort(),
                    billingCharge == null ? "-" : billingCharge.getChargeNo(),
                    billingCharge == null ? null : billingCharge.getInstancePort(),
                    instanceInfo.getPort(), elapsed);
            auditRecorder.record("DISPATCH_CREATED", "ORDER", order.getOrderNo(), "SUCCESS",
                    "container=" + containerNo + "; driver=" + driverCode + "; billing="
                            + (billingCharge == null ? "-" : billingCharge.getChargeNo()));
            notificationRecorder.record("NOTIFICATION_DISPATCH_CREATED", Map.of(
                            "orderNo", order.getOrderNo(),
                            "containerNo", containerNo),
                    "OPERATOR", "ORDER", order.getOrderNo(), order.getCreatedBy());
            return DispatchResult.builder()
                    .order(toView(order))
                    .container(dispatchedContainer)
                    .driver(assignedDriver)
                    .billingCharge(billingCharge)
                    .containerServicePort(containerCheck.getInstancePort())
                    .driverServicePort(driverCheck.getInstancePort())
                    .billingServicePort(billingCharge == null ? null : billingCharge.getInstancePort())
                    .customsServicePort(customsCheck == null ? null : customsCheck.getInstancePort())
                    .customsStatus(customsCheck == null ? "SKIPPED" : customsCheck.getStatus())
                    .dispatchServicePort(instanceInfo.getPort())
                    .elapsedMs(elapsed)
                    .governance("Sentinel[createDispatchOrder] + OpenFeign + LoadBalancer + MySQL 8")
                    .message("Gate-out confirmed. Container, driver and billing states were updated through three remote services.")
                    .build();
        } catch (RuntimeException ex) {
            safeReleaseContainer(containerNo, "order persistence failed");
            safeReleaseDriver(driverCode, "order persistence failed");
            throw ex;
        }
    }

    private BizException businessRejection(String prefix, String reasonCode, String reason) {
        int code = "CONTAINER_NOT_FOUND".equals(reasonCode) || "DRIVER_NOT_FOUND".equals(reasonCode)
                ? ResultCode.NOT_FOUND.getCode() : ResultCode.CONFLICT.getCode();
        return new BizException(code, prefix + " [" + reasonCode + "]: " + reason);
    }

    private DispatchOrder buildOrder(DispatchRequest request, String createdBy, String driverCode,
                                     String containerNo, DriverView driver, ContainerCheckResponse containerCheck) {
        LocalDateTime now = LocalDateTime.now();
        BigDecimal distance = request.getDistanceKm() == null
                ? runtimeConfig.getDefaultDistanceKm() : request.getDistanceKm();
        String priority = request.getPriority() == null ? "NORMAL" : request.getPriority().trim().toUpperCase();
        BigDecimal multiplier = switch (priority) {
            case "URGENT" -> new BigDecimal("1.50");
            case "HIGH" -> BigDecimal.ONE;
            default -> BigDecimal.ZERO;
        };
        BigDecimal baseFee = runtimeConfig.getBaseFee();
        BigDecimal distanceFee = runtimeConfig.getPerKm().multiply(distance).setScale(2, RoundingMode.HALF_UP);
        BigDecimal priorityFee = runtimeConfig.getPrioritySurcharge().multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = baseFee.add(distanceFee).add(priorityFee).setScale(2, RoundingMode.HALF_UP);
        DispatchOrder order = new DispatchOrder();
        order.setOrderNo("DO-" + now.format(ORDER_TS) + "-" + SEQUENCE.updateAndGet(i -> i >= 9999 ? 1000 : i + 1));
        order.setContainerNo(containerNo);
        order.setDriverCode(driverCode);
        order.setTruckPlate(driver.getTruckPlate());
        order.setDestination(request.getDestination());
        order.setConsignee(request.getConsignee());
        order.setPriority(priority);
        order.setStatus(Statuses.Order.CONFIRMED);
        order.setDistanceKm(distance);
        order.setBaseFee(baseFee);
        order.setDistanceFee(distanceFee);
        order.setPrioritySurcharge(priorityFee);
        order.setFee(fee);
        order.setCreatedBy(createdBy == null || createdBy.isBlank() ? "operator" : createdBy);
        order.setRemarks(request.getRemarks());
        order.setContainerServicePort(containerCheck.getInstancePort());
        order.setDriverServicePort(driver.getInstancePort());
        order.setCreatedAt(now);
        order.setConfirmedAt(now);
        order.setUpdatedAt(now);
        return order;
    }

    public PageResult<DispatchOrderView> listOrders(long page, long size, String status, String keyword) {
        LambdaQueryWrapper<DispatchOrder> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            wrapper.eq(DispatchOrder::getStatus, status.toUpperCase());
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim().toUpperCase();
            wrapper.and(w -> w.like(DispatchOrder::getOrderNo, k)
                    .or().like(DispatchOrder::getContainerNo, k)
                    .or().like(DispatchOrder::getDriverCode, k)
                    .or().like(DispatchOrder::getDestination, k)
                    .or().like(DispatchOrder::getConsignee, k));
        }
        wrapper.orderByDesc(DispatchOrder::getCreatedAt);
        Page<DispatchOrder> result = orderMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.<DispatchOrderView>builder()
                .records(result.getRecords().stream().map(this::toView).toList())
                .total(result.getTotal())
                .page(result.getCurrent())
                .size(result.getSize())
                .pages(result.getPages())
                .build();
    }

    public DispatchResult getOrder(String orderNo) {
        DispatchOrder order = orderMapper.selectOne(new LambdaQueryWrapper<DispatchOrder>()
                .eq(DispatchOrder::getOrderNo, orderNo));
        if (order == null) {
            throw BizException.notFound("Dispatch order " + orderNo + " was not found");
        }
        ContainerView container = null;
        DriverView driver = null;
        try {
            container = RemoteResults.unwrap(containerClient.get(order.getContainerNo()), "yard-container-service");
        } catch (Exception ex) {
            log.warn("Container detail unavailable for order {}: {}", orderNo, ex.getMessage());
        }
        try {
            driver = RemoteResults.unwrap(driverClient.get(order.getDriverCode()), "yard-driver-service");
        } catch (Exception ex) {
            log.warn("Driver detail unavailable for order {}: {}", orderNo, ex.getMessage());
        }
        return DispatchResult.builder()
                .order(toView(order))
                .container(container)
                .driver(driver)
                .containerServicePort(order.getContainerServicePort())
                .driverServicePort(order.getDriverServicePort())
                .dispatchServicePort(instanceInfo.getPort())
                .elapsedMs(0)
                .governance("Read-through aggregation via OpenFeign")
                .message("Order detail with live container and driver state")
                .build();
    }

    public DispatchOrderView completeOrder(String orderNo) {
        DispatchOrder order = requireOrder(orderNo);
        if (!Statuses.Order.CONFIRMED.equals(order.getStatus())) {
            throw BizException.conflict("Only CONFIRMED orders can be completed; current status is " + order.getStatus());
        }
        RemoteResults.require(driverClient.release(order.getDriverCode()), "yard-driver-service");
        order.setStatus(Statuses.Order.COMPLETED);
        order.setCompletedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        auditRecorder.record("DISPATCH_COMPLETED", "ORDER", orderNo, "SUCCESS",
                "container=" + order.getContainerNo() + "; driver=" + order.getDriverCode());
        return toView(order);
    }

    public DispatchOrderView cancelOrder(String orderNo, String reason) {
        DispatchOrder order = requireOrder(orderNo);
        if (!Statuses.Order.CONFIRMED.equals(order.getStatus())) {
            throw BizException.conflict("Only CONFIRMED orders can be cancelled; current status is " + order.getStatus());
        }
        // Billing is a blocking check: reverse the charge before releasing yard state.
        RemoteResults.require(billingClient.voidByOrder(orderNo), "yard-billing-service");
        RemoteResults.require(driverClient.release(order.getDriverCode()), "yard-driver-service");
        RemoteResults.require(containerClient.release(order.getContainerNo()), "yard-container-service");
        order.setStatus(Statuses.Order.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        order.setCancelReason(reason == null || reason.isBlank() ? "Cancelled by operator" : reason.trim());
        orderMapper.updateById(order);
        log.info("Dispatch {} cancelled; driver and container released", orderNo);
        auditRecorder.record("DISPATCH_CANCELLED", "ORDER", orderNo, "SUCCESS",
                "container=" + order.getContainerNo() + "; driver=" + order.getDriverCode()
                        + "; reason=" + order.getCancelReason());
        notificationRecorder.record("NOTIFICATION_DISPATCH_CANCELLED", Map.of(
                        "orderNo", orderNo),
                "OPERATOR", "ORDER", orderNo, order.getCreatedBy());
        return toView(order);
    }

    public DispatchStats stats() {
        List<DispatchOrder> all = orderMapper.selectList(null);
        long confirmed = all.stream().filter(o -> Statuses.Order.CONFIRMED.equals(o.getStatus())).count();
        long completed = all.stream().filter(o -> Statuses.Order.COMPLETED.equals(o.getStatus())).count();
        long cancelled = all.stream().filter(o -> Statuses.Order.CANCELLED.equals(o.getStatus())).count();
        long today = all.stream().filter(o -> o.getCreatedAt() != null
                && o.getCreatedAt().toLocalDate().equals(LocalDate.now())).count();
        BigDecimal totalFee = all.stream().filter(o -> o.getFee() != null)
                .map(DispatchOrder::getFee).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal avg = all.isEmpty() ? BigDecimal.ZERO
                : totalFee.divide(BigDecimal.valueOf(all.size()), 2, RoundingMode.HALF_UP);
        return DispatchStats.builder()
                .total(all.size()).confirmed(confirmed).completed(completed).cancelled(cancelled)
                .todayCount(today).totalFee(totalFee).averageFee(avg)
                .instancePort(instanceInfo.getPort())
                .generatedAt(LocalDateTime.now().toString())
                .build();
    }

    public DashboardSummary dashboard() {
        ContainerStats containerStats;
        DriverStats driverStats;
        try {
            containerStats = RemoteResults.unwrap(containerClient.stats(), "yard-container-service");
        } catch (Exception ex) {
            log.warn("Container stats aggregation failed: {}", ex.toString());
            containerStats = ContainerStats.builder().instancePort(null)
                    .generatedAt(LocalDateTime.now().toString()).build();
        }
        try {
            driverStats = RemoteResults.unwrap(driverClient.stats(), "yard-driver-service");
        } catch (Exception ex) {
            log.warn("Driver stats aggregation failed: {}", ex.toString());
            driverStats = DriverStats.builder().instancePort(null)
                    .generatedAt(LocalDateTime.now().toString()).build();
        }
        List<DispatchOrder> recent = orderMapper.selectList(new LambdaQueryWrapper<DispatchOrder>()
                .orderByDesc(DispatchOrder::getCreatedAt).last("LIMIT 6"));
        return DashboardSummary.builder()
                .containerStats(containerStats)
                .driverStats(driverStats)
                .dispatchStats(stats())
                .recentOrders(recent.stream().map(this::toView).toList())
                .dispatchInstancePort(instanceInfo.getPort())
                .generatedAt(LocalDateTime.now().toString())
                .build();
    }

    public Map<String, Object> resetDemo() {
        int deleted = orderMapper.delete(null);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deletedOrders", deleted);
        try {
            data.put("containerReset", RemoteResults.unwrap(containerClient.reset(), "yard-container-service"));
        } catch (Exception ex) {
            data.put("containerReset", "FAILED: " + ex.getMessage());
        }
        try {
            data.put("driverReset", RemoteResults.unwrap(driverClient.reset(), "yard-driver-service"));
        } catch (Exception ex) {
            data.put("driverReset", "FAILED: " + ex.getMessage());
        }
        try {
            data.put("billingReset", RemoteResults.unwrap(billingClient.reset(), "yard-billing-service"));
        } catch (Exception ex) {
            data.put("billingReset", "FAILED: " + ex.getMessage());
        }
        try {
            data.put("customsReset", RemoteResults.unwrap(customsClient.reset(), "yard-customs-service"));
        } catch (Exception ex) {
            data.put("customsReset", "FAILED: " + ex.getMessage());
        }
        try {
            data.put("auditReset", RemoteResults.unwrap(auditClient.reset(), "yard-audit-service"));
        } catch (Exception ex) {
            data.put("auditReset", "FAILED: " + ex.getMessage());
        }
        try {
            data.put("notificationReset", RemoteResults.unwrap(notificationClient.reset(), "yard-notification-service"));
        } catch (Exception ex) {
            data.put("notificationReset", "FAILED: " + ex.getMessage());
        }
        data.put("dispatchPort", instanceInfo.getPort());
        return data;
    }

    private void safeReleaseDriver(String driverCode, String reason) {
        try {
            driverClient.release(driverCode);
        } catch (Exception ex) {
            log.warn("Compensation failed: release driver {} after {}: {}", driverCode, reason, ex.getMessage());
        }
    }

    private void safeReleaseContainer(String containerNo, String reason) {
        try {
            containerClient.release(containerNo);
        } catch (Exception ex) {
            log.warn("Compensation failed: release container {} after {}: {}", containerNo, reason, ex.getMessage());
        }
    }

    private DispatchOrder requireOrder(String orderNo) {
        DispatchOrder order = orderMapper.selectOne(new LambdaQueryWrapper<DispatchOrder>()
                .eq(DispatchOrder::getOrderNo, orderNo));
        if (order == null) {
            throw BizException.notFound("Dispatch order " + orderNo + " was not found");
        }
        return order;
    }

    public DispatchOrderView toView(DispatchOrder order) {
        if (order == null) {
            return null;
        }
        return DispatchOrderView.builder()
                .id(order.getId())
                .orderNo(order.getOrderNo())
                .containerNo(order.getContainerNo())
                .driverCode(order.getDriverCode())
                .truckPlate(order.getTruckPlate())
                .destination(order.getDestination())
                .consignee(order.getConsignee())
                .priority(order.getPriority())
                .status(order.getStatus())
                .distanceKm(order.getDistanceKm())
                .fee(order.getFee())
                .baseFee(order.getBaseFee())
                .distanceFee(order.getDistanceFee())
                .prioritySurcharge(order.getPrioritySurcharge())
                .createdBy(order.getCreatedBy())
                .remarks(order.getRemarks())
                .containerServicePort(order.getContainerServicePort())
                .driverServicePort(order.getDriverServicePort())
                .createdAt(order.getCreatedAt())
                .confirmedAt(order.getConfirmedAt())
                .completedAt(order.getCompletedAt())
                .cancelledAt(order.getCancelledAt())
                .updatedAt(order.getUpdatedAt())
                .cancelReason(order.getCancelReason())
                .build();
    }

    private String normalize(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }
}
