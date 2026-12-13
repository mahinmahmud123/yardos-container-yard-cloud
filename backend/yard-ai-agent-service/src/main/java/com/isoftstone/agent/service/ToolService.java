package com.isoftstone.agent.service;

import com.isoftstone.agent.client.AuditClient;
import com.isoftstone.agent.client.BillingClient;
import com.isoftstone.agent.client.ContainerClient;
import com.isoftstone.agent.client.CustomsClient;
import com.isoftstone.agent.client.DashboardClient;
import com.isoftstone.agent.client.DriverClient;
import com.isoftstone.agent.client.FeignSupportConfig;
import com.isoftstone.agent.config.AgentRuntimeConfig;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.container.ContainerView;
import com.isoftstone.common.dto.customs.CustomsCheckRequest;
import com.isoftstone.common.dto.customs.CustomsCheckResponse;
import com.isoftstone.common.dto.dispatch.DashboardSummary;
import com.isoftstone.common.dto.driver.DriverView;
import com.isoftstone.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Tool layer of the agent. Every tool delegates to an existing service through
 * Feign with the caller's JWT forwarded by {@link FeignSupportConfig}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ToolService {

    private final ContainerClient containerClient;
    private final DriverClient driverClient;
    private final CustomsClient customsClient;
    private final BillingClient billingClient;
    private final DashboardClient dashboardClient;
    private final AuditClient auditClient;
    private final AgentRuntimeConfig runtimeConfig;

    public record ToolOutcome(String tool, boolean ok, String detail, Object data) {
    }

    public ToolOutcome yardSummary() {
        long started = System.currentTimeMillis();
        try {
            DashboardSummary summary = unwrap(dashboardClient.summary(), "yard-dispatch-service");
            int total = summary.getContainerStats() == null ? 0 : (int) summary.getContainerStats().getTotal();
            int drivers = summary.getDriverStats() == null ? 0 : (int) summary.getDriverStats().getAvailable();
            return new ToolOutcome("get_yard_summary", true,
                    total + " containers, " + drivers + " available drivers", summary);
        } catch (Exception ex) {
            return new ToolOutcome("get_yard_summary", false, ex.getMessage(), null);
        }
    }

    public ToolOutcome listContainers(String status) {
        try {
            List<ContainerView> all = unwrap(containerClient.list(), "yard-container-service");
            List<ContainerView> filtered = all.stream()
                    .filter(c -> status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)
                            || status.equalsIgnoreCase(c.getStatus()))
                    .toList();
            long inYard = filtered.stream().filter(c -> "IN_YARD".equalsIgnoreCase(c.getStatus())).count();
            return new ToolOutcome("list_containers", true,
                    filtered.size() + " containers (" + inYard + " in yard)", filtered);
        } catch (Exception ex) {
            return new ToolOutcome("list_containers", false, ex.getMessage(), null);
        }
    }

    public ToolOutcome availableDrivers() {
        try {
            List<DriverView> drivers = unwrap(driverClient.available(), "yard-driver-service").stream()
                    .filter(this::eligible)
                    .sorted(Comparator.comparing(DriverView::getRating).reversed())
                    .toList();
            String top = drivers.isEmpty() ? "-" : drivers.get(0).getDriverCode();
            return new ToolOutcome("list_available_drivers", true,
                    drivers.size() + " qualified drivers, best=" + top, drivers);
        } catch (Exception ex) {
            return new ToolOutcome("list_available_drivers", false, ex.getMessage(), null);
        }
    }

    public ToolOutcome checkCustoms(String containerNo) {
        try {
            CustomsCheckRequest request = CustomsCheckRequest.builder()
                    .requiredClearance(runtimeConfig.getMinClearance())
                    .build();
            CustomsCheckResponse response = unwrap(customsClient.check(containerNo, request), "yard-customs-service");
            return new ToolOutcome("check_customs", true,
                    containerNo + ": " + response.getStatus() + "/" + response.getReasonCode(), response);
        } catch (Exception ex) {
            return new ToolOutcome("check_customs", false, ex.getMessage(), null);
        }
    }

    public ToolOutcome estimateCharge(BigDecimal distanceKm, Integer weightKg) {
        try {
            Map<String, Object> quote = unwrap(billingClient.estimate(distanceKm, weightKg), "yard-billing-service");
            return new ToolOutcome("estimate_charge", true,
                    quote.get("totalAmount") + " " + quote.get("currency"), quote);
        } catch (Exception ex) {
            return new ToolOutcome("estimate_charge", false, ex.getMessage(), null);
        }
    }

    public ToolOutcome containerDetail(String containerNo) {
        try {
            ContainerView view = unwrap(containerClient.get(containerNo), "yard-container-service");
            return new ToolOutcome("get_container_detail", true,
                    view.getContainerNo() + " " + view.getStatus() + " " + view.getWeightKg() + " kg", view);
        } catch (Exception ex) {
            return new ToolOutcome("get_container_detail", false, ex.getMessage(), null);
        }
    }

    public ToolOutcome customsDeclarations() {
        try {
            List<Map<String, Object>> rows = unwrap(customsClient.list(null), "yard-customs-service");
            long holds = rows.stream().filter(r -> "HOLD".equalsIgnoreCase(String.valueOf(r.get("status")))).count();
            return new ToolOutcome("list_customs_declarations", true,
                    rows.size() + " declarations (" + holds + " on hold)", rows);
        } catch (Exception ex) {
            return new ToolOutcome("list_customs_declarations", false, ex.getMessage(), null);
        }
    }

    public ToolOutcome billingCharges() {
        try {
            List<Map<String, Object>> rows = unwrap(billingClient.charges(null), "yard-billing-service");
            long paid = rows.stream().filter(r -> "PAID".equalsIgnoreCase(String.valueOf(r.get("status")))).count();
            return new ToolOutcome("list_billing_charges", true,
                    rows.size() + " charges (" + paid + " paid)", rows);
        } catch (Exception ex) {
            return new ToolOutcome("list_billing_charges", false, ex.getMessage(), null);
        }
    }

    public ToolOutcome billingStats() {
        try {
            Map<String, Object> stats = unwrap(billingClient.stats(), "yard-billing-service");
            return new ToolOutcome("get_billing_stats", true,
                    "paid=" + stats.get("paid") + ", pending=" + stats.get("pending"), stats);
        } catch (Exception ex) {
            return new ToolOutcome("get_billing_stats", false, ex.getMessage(), null);
        }
    }

    public ToolOutcome auditEvents() {
        try {
            List<Map<String, Object>> rows = unwrap(auditClient.recent(10), "yard-audit-service");
            return new ToolOutcome("get_audit_events", true, rows.size() + " recent audit events", rows);
        } catch (Exception ex) {
            return new ToolOutcome("get_audit_events", false, ex.getMessage(), null);
        }
    }

    public boolean eligible(DriverView driver) {
        if (driver == null) {
            return false;
        }
        boolean available = "AVAILABLE".equalsIgnoreCase(driver.getStatus());
        boolean unexpired = driver.getQualificationExpiry() == null
                || !driver.getQualificationExpiry().isBefore(LocalDate.now());
        int max = driver.getMaxLoads() == null ? 1 : driver.getMaxLoads();
        int active = driver.getActiveLoads() == null ? 0 : driver.getActiveLoads();
        return available && unexpired && active < max;
    }

    private <T> T unwrap(Result<T> result, String service) {
        if (result == null) {
            throw BizException.unavailable(service + " returned an empty response");
        }
        if (!result.isSuccess()) {
            throw new BizException(result.getCode(), service + ": " + result.getMessage());
        }
        return result.getData();
    }
}
