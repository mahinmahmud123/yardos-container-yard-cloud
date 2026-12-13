package com.isoftstone.billing.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.isoftstone.billing.config.BillingRuntimeConfig;
import com.isoftstone.billing.config.InstanceInfo;
import com.isoftstone.billing.client.AuditRecorder;
import com.isoftstone.billing.client.NotificationRecorder;
import com.isoftstone.billing.domain.BillingCharge;
import com.isoftstone.billing.mapper.BillingChargeMapper;
import com.isoftstone.common.domain.Statuses;
import com.isoftstone.common.dto.billing.BillingChargeRequest;
import com.isoftstone.common.dto.billing.BillingChargeView;
import com.isoftstone.common.dto.billing.BillingStats;
import com.isoftstone.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingService {

    private static final DateTimeFormatter CHARGE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final AtomicInteger SEQUENCE = new AtomicInteger(1000);

    private final BillingChargeMapper chargeMapper;
    private final BillingRuntimeConfig runtimeConfig;
    private final InstanceInfo instanceInfo;
    private final AuditRecorder auditRecorder;
    private final NotificationRecorder notificationRecorder;

    @Transactional
    public BillingChargeView create(BillingChargeRequest request) {
        BillingCharge existing = findByOrder(request.getOrderNo());
        if (existing != null) {
            return toView(existing);
        }

        BigDecimal distance = request.getDistanceKm() == null
                ? BigDecimal.ZERO : request.getDistanceKm();
        int weight = request.getWeightKg() == null ? 0 : request.getWeightKg();
        BigDecimal baseFee = runtimeConfig.getBaseFee().setScale(2, RoundingMode.HALF_UP);
        BigDecimal distanceFee = runtimeConfig.getPerKm().multiply(distance).setScale(2, RoundingMode.HALF_UP);
        BigDecimal weightSurcharge = runtimeConfig.getPerKg()
                .multiply(BigDecimal.valueOf(weight)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = baseFee.add(distanceFee).add(weightSurcharge).setScale(2, RoundingMode.HALF_UP);

        LocalDateTime now = LocalDateTime.now();
        BillingCharge charge = new BillingCharge();
        charge.setChargeNo("BC-" + now.format(CHARGE_TS) + "-"
                + SEQUENCE.updateAndGet(i -> i >= 9999 ? 1000 : i + 1));
        charge.setOrderNo(request.getOrderNo().trim().toUpperCase());
        charge.setContainerNo(request.getContainerNo().trim().toUpperCase());
        charge.setDriverCode(request.getDriverCode().trim().toUpperCase());
        charge.setDistanceKm(distance);
        charge.setWeightKg(weight);
        charge.setBaseFee(baseFee);
        charge.setDistanceFee(distanceFee);
        charge.setWeightSurcharge(weightSurcharge);
        charge.setTotalAmount(total);
        charge.setCurrency(runtimeConfig.getCurrency());
        charge.setStatus(Statuses.Billing.PENDING);
        charge.setCreatedAt(now);
        charge.setUpdatedAt(now);
        try {
            chargeMapper.insert(charge);
        } catch (DuplicateKeyException ex) {
            BillingCharge concurrent = findByOrder(charge.getOrderNo());
            if (concurrent != null) {
                return toView(concurrent);
            }
            throw ex;
        }
        log.info("Charge {} created for order {}: base={}, distance={}, weight={}, total={} {}, port={}",
                charge.getChargeNo(), charge.getOrderNo(), baseFee, distanceFee, weightSurcharge,
                total, charge.getCurrency(), instanceInfo.getPort());
        auditRecorder.record("BILLING_CHARGED", "CHARGE", charge.getChargeNo(), "SUCCESS",
                "order=" + charge.getOrderNo() + "; total=" + total + " " + charge.getCurrency());
        notificationRecorder.record("NOTIFICATION_BILLING_CHARGED", Map.of(
                        "chargeNo", charge.getChargeNo(),
                        "amount", total.toPlainString(),
                        "currency", charge.getCurrency()),
                "ADMIN", "CHARGE", charge.getChargeNo(), "system");
        return toView(charge);
    }

    public List<BillingChargeView> list(String status, String keyword) {
        LambdaQueryWrapper<BillingCharge> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            wrapper.eq(BillingCharge::getStatus, status.trim().toUpperCase());
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim().toUpperCase();
            wrapper.and(w -> w.like(BillingCharge::getChargeNo, k)
                    .or().like(BillingCharge::getOrderNo, k)
                    .or().like(BillingCharge::getContainerNo, k)
                    .or().like(BillingCharge::getDriverCode, k));
        }
        wrapper.orderByDesc(BillingCharge::getCreatedAt);
        return chargeMapper.selectList(wrapper).stream().map(this::toView).toList();
    }

    public BillingChargeView get(String chargeNo) {
        BillingCharge charge = chargeMapper.selectOne(new LambdaQueryWrapper<BillingCharge>()
                .eq(BillingCharge::getChargeNo, chargeNo.trim().toUpperCase()));
        if (charge == null) {
            throw BizException.notFound("Charge " + chargeNo + " was not found");
        }
        return toView(charge);
    }

    @Transactional
    public BillingChargeView pay(String chargeNo) {
        String number = chargeNo.trim().toUpperCase();
        LocalDateTime now = LocalDateTime.now();
        int rows = chargeMapper.update(null, new LambdaUpdateWrapper<BillingCharge>()
                .eq(BillingCharge::getChargeNo, number)
                .eq(BillingCharge::getStatus, Statuses.Billing.PENDING)
                .set(BillingCharge::getStatus, Statuses.Billing.PAID)
                .set(BillingCharge::getPaidAt, now)
                .set(BillingCharge::getUpdatedAt, now));
        BillingCharge charge = chargeMapper.selectOne(new LambdaQueryWrapper<BillingCharge>()
                .eq(BillingCharge::getChargeNo, number));
        if (charge == null) {
            throw BizException.notFound("Charge " + chargeNo + " was not found");
        }
        if (rows == 0 && Statuses.Billing.VOID.equals(charge.getStatus())) {
            throw BizException.conflict("Charge " + number + " is VOID and cannot be paid");
        }
        log.info("Charge {} payment state={}, rows={}, port={}", number, charge.getStatus(), rows,
                instanceInfo.getPort());
        return toView(charge);
    }

    @Transactional
    public BillingChargeView voidByOrder(String orderNo) {
        String number = orderNo.trim().toUpperCase();
        BillingCharge charge = chargeMapper.selectOne(new LambdaQueryWrapper<BillingCharge>()
                .eq(BillingCharge::getOrderNo, number)
                .orderByDesc(BillingCharge::getCreatedAt)
                .last("LIMIT 1"));
        if (charge == null) {
            return null;
        }
        if (Statuses.Billing.VOID.equals(charge.getStatus())) {
            return toView(charge);
        }
        if (Statuses.Billing.PAID.equals(charge.getStatus())) {
            throw BizException.conflict("Charge " + charge.getChargeNo()
                    + " is PAID; a refund flow is required before voiding");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = chargeMapper.update(null, new LambdaUpdateWrapper<BillingCharge>()
                .eq(BillingCharge::getId, charge.getId())
                .eq(BillingCharge::getStatus, Statuses.Billing.PENDING)
                .set(BillingCharge::getStatus, Statuses.Billing.VOID)
                .set(BillingCharge::getVoidedAt, now)
                .set(BillingCharge::getVoidReason, "Dispatch order cancelled")
                .set(BillingCharge::getUpdatedAt, now));
        if (rows == 0) {
            throw BizException.conflict("Charge " + charge.getChargeNo()
                    + " changed concurrently; refresh and retry");
        }
        BillingCharge updated = chargeMapper.selectById(charge.getId());
        log.info("Charge {} voided with order {}, port={}", updated.getChargeNo(), number,
                instanceInfo.getPort());
        auditRecorder.record("BILLING_VOIDED", "CHARGE", updated.getChargeNo(), "SUCCESS",
                "order=" + number + "; reason=" + updated.getVoidReason());
        return toView(updated);
    }

    /**
     * Read-only quote used by the AI dispatcher before it proposes an order.
     * It applies the same fee formula as {@link #create(BillingChargeRequest)}.
     */
    public Map<String, Object> estimate(BigDecimal distanceKm, Integer weightKg) {
        BigDecimal distance = distanceKm == null ? BigDecimal.ZERO : distanceKm.max(BigDecimal.ZERO);
        int weight = weightKg == null ? 0 : Math.max(weightKg, 0);
        BigDecimal baseFee = runtimeConfig.getBaseFee().setScale(2, RoundingMode.HALF_UP);
        BigDecimal distanceFee = runtimeConfig.getPerKm().multiply(distance).setScale(2, RoundingMode.HALF_UP);
        BigDecimal weightSurcharge = runtimeConfig.getPerKg()
                .multiply(BigDecimal.valueOf(weight)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = baseFee.add(distanceFee).add(weightSurcharge).setScale(2, RoundingMode.HALF_UP);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("distanceKm", distance);
        data.put("weightKg", weight);
        data.put("baseFee", baseFee);
        data.put("distanceFee", distanceFee);
        data.put("weightSurcharge", weightSurcharge);
        data.put("totalAmount", total);
        data.put("currency", runtimeConfig.getCurrency());
        data.put("instancePort", instanceInfo.getPort());
        return data;
    }

    public BillingStats stats() {
        List<BillingCharge> all = chargeMapper.selectList(null);
        long pending = all.stream().filter(c -> Statuses.Billing.PENDING.equals(c.getStatus())).count();
        long paid = all.stream().filter(c -> Statuses.Billing.PAID.equals(c.getStatus())).count();
        long voided = all.stream().filter(c -> Statuses.Billing.VOID.equals(c.getStatus())).count();
        BigDecimal total = sum(all);
        BigDecimal pendingAmount = sum(all.stream()
                .filter(c -> Statuses.Billing.PENDING.equals(c.getStatus())).toList());
        BigDecimal paidAmount = sum(all.stream()
                .filter(c -> Statuses.Billing.PAID.equals(c.getStatus())).toList());
        return BillingStats.builder()
                .total(all.size()).pending(pending).paid(paid).voided(voided)
                .totalAmount(total).pendingAmount(pendingAmount).paidAmount(paidAmount)
                .currency(runtimeConfig.getCurrency())
                .instancePort(instanceInfo.getPort())
                .generatedAt(LocalDateTime.now().toString())
                .build();
    }

    public int resetDemoState() {
        return chargeMapper.delete(null);
    }

    private BigDecimal sum(List<BillingCharge> charges) {
        return charges.stream()
                .map(BillingCharge::getTotalAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BillingCharge findByOrder(String orderNo) {
        if (orderNo == null || orderNo.isBlank()) {
            return null;
        }
        return chargeMapper.selectOne(new LambdaQueryWrapper<BillingCharge>()
                .eq(BillingCharge::getOrderNo, orderNo.trim().toUpperCase())
                .orderByDesc(BillingCharge::getCreatedAt)
                .last("LIMIT 1"));
    }

    public BillingChargeView toView(BillingCharge charge) {
        if (charge == null) {
            return null;
        }
        return BillingChargeView.builder()
                .id(charge.getId())
                .chargeNo(charge.getChargeNo())
                .orderNo(charge.getOrderNo())
                .containerNo(charge.getContainerNo())
                .driverCode(charge.getDriverCode())
                .distanceKm(charge.getDistanceKm())
                .weightKg(charge.getWeightKg())
                .baseFee(charge.getBaseFee())
                .distanceFee(charge.getDistanceFee())
                .weightSurcharge(charge.getWeightSurcharge())
                .totalAmount(charge.getTotalAmount())
                .currency(charge.getCurrency())
                .status(charge.getStatus())
                .createdAt(charge.getCreatedAt())
                .paidAt(charge.getPaidAt())
                .voidedAt(charge.getVoidedAt())
                .voidReason(charge.getVoidReason())
                .instancePort(instanceInfo.getPort())
                .build();
    }
}
