package com.isoftstone.driver.web;

import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.driver.DriverCheckResponse;
import com.isoftstone.common.dto.driver.DriverStats;
import com.isoftstone.common.dto.driver.DriverStatusUpdateRequest;
import com.isoftstone.common.dto.driver.DriverView;
import com.isoftstone.driver.config.InstanceInfo;
import com.isoftstone.driver.service.DriverService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/drivers")
@RequiredArgsConstructor
public class DriverController {

    private final DriverService driverService;
    private final InstanceInfo instanceInfo;
    private final CacheManager cacheManager;

    @GetMapping
    public Result<List<DriverView>> list(@RequestParam(required = false) String status,
                                         @RequestParam(required = false) String keyword) {
        return Result.success(driverService.search(status, keyword));
    }

    @GetMapping("/available")
    public Result<List<DriverView>> available() {
        return Result.success(driverService.available());
    }

    @GetMapping("/stats")
    public Result<DriverStats> stats() {
        return Result.success(driverService.stats());
    }

    @GetMapping("/instance")
    public Result<Map<String, Object>> instance() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-driver-service");
        data.put("instanceId", instanceInfo.instanceId());
        data.put("port", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        return Result.success(data);
    }

    @GetMapping("/{driverCode}")
    public Result<DriverView> get(@PathVariable String driverCode) {
        return Result.success(driverService.getByCode(driverCode));
    }

    @PostMapping("/{driverCode}/check")
    public Result<DriverCheckResponse> check(@PathVariable String driverCode) {
        return Result.success(driverService.checkDispatch(driverCode));
    }

    @PostMapping("/{driverCode}/assign")
    public Result<DriverView> assign(@PathVariable String driverCode) {
        return Result.success(driverService.assign(driverCode));
    }

    @PostMapping("/{driverCode}/release")
    public Result<DriverView> release(@PathVariable String driverCode) {
        return Result.success(driverService.release(driverCode));
    }

    @PutMapping("/{driverCode}/status")
    public Result<DriverView> updateStatus(@PathVariable String driverCode,
                                           @Valid @RequestBody DriverStatusUpdateRequest request) {
        return Result.success(driverService.updateStatus(driverCode, request.getTargetStatus()));
    }

    @GetMapping("/cache-stats")
    public Result<Map<String, Object>> cacheStats() {
        Map<String, Object> caches = new LinkedHashMap<>();
        for (String name : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(name);
            CacheStats stats = cache instanceof CaffeineCache cc
                    ? cc.getNativeCache().stats() : CacheStats.empty();
            long size = cache instanceof CaffeineCache cc ? cc.getNativeCache().estimatedSize() : 0;
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("size", size);
            entry.put("hits", stats.hitCount());
            entry.put("misses", stats.missCount());
            entry.put("hitRate", stats.hitRate());
            caches.put(name, entry);
        }
        return Result.success(Map.of("instancePort", instanceInfo.getPort(), "caches", caches,
                "checkedAt", Instant.now().toString()));
    }

    @PostMapping("/admin/reset")
    public Result<Map<String, Object>> reset() {
        int updated = driverService.resetDemoState();
        return Result.success(Map.of("resetDrivers", updated, "instancePort", instanceInfo.getPort()));
    }
}
