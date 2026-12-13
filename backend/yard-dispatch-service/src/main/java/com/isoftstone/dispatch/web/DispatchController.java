package com.isoftstone.dispatch.web;

import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.dispatch.DispatchOrderView;
import com.isoftstone.common.dto.dispatch.DispatchRequest;
import com.isoftstone.common.dto.dispatch.DispatchResult;
import com.isoftstone.common.exception.BizException;
import com.isoftstone.dispatch.governance.SentinelRules;
import com.isoftstone.dispatch.config.InstanceInfo;
import com.isoftstone.dispatch.service.DispatchService;
import com.alibaba.csp.sentinel.annotation.SentinelResource;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/dispatch")
@RequiredArgsConstructor
public class DispatchController {

    private final DispatchService dispatchService;
    private final InstanceInfo instanceInfo;

    /**
     * Sentinel wraps the whole orchestration. BizException is ignored so business
     * rule failures keep their 400/404/409 code; infrastructure failures hit the
     * fallback and rate-limit rejections hit the blockHandler.
     */
    @PostMapping("/orders")
    @SentinelResource(value = SentinelRules.CREATE_DISPATCH,
            blockHandler = "createBlocked",
            fallback = "createFallback",
            exceptionsToIgnore = BizException.class)
    public ResponseEntity<Result<DispatchResult>> create(@Valid @RequestBody DispatchRequest request,
                                                         @RequestHeader(value = "X-User-Name", required = false) String operator) {
        return ResponseEntity.ok(Result.success(dispatchService.create(request, operator)));
    }

    public ResponseEntity<Result<DispatchResult>> createBlocked(DispatchRequest request, String operator, BlockException ex) {
        log.warn("Sentinel blocked dispatch order for container={}, driver={}", request.getContainerNo(), request.getDriverCode());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(
                Result.error(429, "Dispatch traffic is rate-limited by Sentinel. Please retry in a moment.",
                        DispatchResult.builder()
                                .message("Blocked by Sentinel flow rule on " + SentinelRules.CREATE_DISPATCH)
                                .governance("blockHandler -> HTTP 429")
                                .build()));
    }

    public ResponseEntity<Result<DispatchResult>> createFallback(DispatchRequest request, String operator, Throwable ex) {
        log.warn("Sentinel fallback for dispatch order: {}", ex.toString());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                Result.error(503, "Dispatch orchestration is temporarily degraded: " + ex.getMessage(),
                        DispatchResult.builder()
                                .message("Fallback response: no order was created and no state was changed")
                                .governance("fallback -> HTTP 503")
                                .build()));
    }

    @GetMapping("/orders")
    public Result<com.isoftstone.common.dto.PageResult<DispatchOrderView>> list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return Result.success(dispatchService.listOrders(Math.max(page, 1), Math.min(Math.max(size, 1), 100), status, keyword));
    }

    @GetMapping("/orders/{orderNo}")
    public Result<DispatchResult> detail(@PathVariable String orderNo) {
        return Result.success(dispatchService.getOrder(orderNo));
    }

    @PostMapping("/orders/{orderNo}/complete")
    public Result<DispatchOrderView> complete(@PathVariable String orderNo) {
        return Result.success(dispatchService.completeOrder(orderNo));
    }

    @PostMapping("/orders/{orderNo}/cancel")
    public Result<DispatchOrderView> cancel(@PathVariable String orderNo,
                                            @RequestParam(required = false) String reason) {
        return Result.success(dispatchService.cancelOrder(orderNo, reason));
    }

    @GetMapping("/stats")
    public Result<com.isoftstone.common.dto.dispatch.DispatchStats> stats() {
        return Result.success(dispatchService.stats());
    }

    @GetMapping("/instance")
    public Result<java.util.Map<String, Object>> instance() {
        return Result.success(java.util.Map.of(
                "service", "yard-dispatch-service",
                "port", instanceInfo.getPort(),
                "timestamp", java.time.Instant.now().toString()));
    }
}
