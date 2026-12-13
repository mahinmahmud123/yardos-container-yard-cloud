package com.isoftstone.container.web;

import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.container.ContainerCheckRequest;
import com.isoftstone.common.dto.container.ContainerCheckResponse;
import com.isoftstone.common.dto.container.ContainerCreateRequest;
import com.isoftstone.common.dto.container.ContainerStats;
import com.isoftstone.common.dto.container.ContainerStatusUpdateRequest;
import com.isoftstone.common.dto.container.ContainerView;
import com.isoftstone.container.config.CacheConfig;
import com.isoftstone.container.config.InstanceInfo;
import com.isoftstone.container.service.ContainerQueryService;
import com.isoftstone.container.service.ContainerService;
import com.isoftstone.container.service.MySqlMonitorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/containers")
@RequiredArgsConstructor
public class ContainerController {

    private final ContainerService containerService;
    private final ContainerQueryService queryService;
    private final InstanceInfo instanceInfo;
    private final CacheManager cacheManager;
    private final MySqlMonitorService mySqlMonitorService;

    @Value("${spring.profiles.active:mysql}")
    private String activeProfile;

    @GetMapping
    public Result<List<ContainerView>> list(@RequestParam(required = false) String status,
                                            @RequestParam(required = false) String keyword) {
        return Result.success(containerService.search(status, keyword));
    }

    @GetMapping("/available")
    public Result<List<ContainerView>> available() {
        return Result.success(containerService.available());
    }

    @GetMapping("/stats")
    public Result<ContainerStats> stats() {
        return Result.success(containerService.stats());
    }

    @GetMapping("/instance")
    public Result<Map<String, Object>> instance() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-container-service");
        data.put("instanceId", instanceInfo.instanceId());
        data.put("port", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        data.put("activeCacheEntries", cacheManager.getCacheNames().size());
        return Result.success(data);
    }

    @GetMapping("/{containerNo}")
    public Result<ContainerView> get(@PathVariable String containerNo) {
        return Result.success(containerService.getByNo(containerNo));
    }

    @GetMapping("/{containerNo}/cache-demo")
    public Result<Map<String, Object>> cacheDemo(@PathVariable String containerNo) {
        Cache cache = cacheManager.getCache(CacheConfig.CACHE_BY_NO);
        if (cache != null) {
            cache.clear();
        }
        String key = containerNo.toUpperCase();
        CacheStats before = cacheStats(CacheConfig.CACHE_BY_NO);

        long firstStart = System.nanoTime();
        ContainerView first = queryService.getByNoCached(key);
        long firstMs = (System.nanoTime() - firstStart) / 1_000_000;

        // About ten repeated reads: one cold miss plus eleven warm hits,
        // so the probe-local hit rate is 11/12 = 91.7%.
        for (int i = 0; i < 10; i++) {
            queryService.getByNoCached(key);
        }

        long secondStart = System.nanoTime();
        ContainerView second = queryService.getByNoCached(key);
        long secondMs = (System.nanoTime() - secondStart) / 1_000_000;

        CacheStats after = cacheStats(CacheConfig.CACHE_BY_NO);
        long hits = Math.max(0, after.hitCount() - before.hitCount());
        long misses = Math.max(0, after.missCount() - before.missCount());
        double probeHitRate = hits + misses == 0 ? 0.0 : (double) hits / (hits + misses);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("container", first);
        data.put("firstCallMs", firstMs);
        data.put("secondCallMs", secondMs);
        String database = "h2".equalsIgnoreCase(activeProfile) ? "H2" : "MySQL";
        data.put("firstCallSource", "CACHE MISS -> " + database);
        data.put("secondCallSource", "CACHE HIT -> Caffeine");
        data.put("probeReads", hits + misses);
        data.put("probeHits", hits);
        data.put("probeMisses", misses);
        data.put("hitRate", probeHitRate);
        data.put("hitCount", hits);
        data.put("missCount", misses);
        data.put("cumulativeHitRate", after.hitRate());
        data.put("instancePort", instanceInfo.getPort());
        data.put("cachedSameInstance", second != null);
        // The gateway load-balances between 8080 and 8082, so the UI must not
        // assume that a later /cache-stats call reaches the same instance that
        // served this probe. Include this instance's own snapshot.
        data.put("cacheStats", cacheSnapshot());
        return Result.success(data);
    }

    @GetMapping("/cache-stats")
    public Result<Map<String, Object>> cacheStats() {
        Map<String, Object> data = cacheSnapshot();
        data.put("checkedAt", Instant.now().toString());
        return Result.success(data);
    }

    private Map<String, Object> cacheSnapshot() {
        Map<String, Object> caches = new LinkedHashMap<>();
        for (String name : cacheManager.getCacheNames()) {
            CacheStats stats = cacheStats(name);
            Cache cache = cacheManager.getCache(name);
            long size = 0;
            if (cache instanceof CaffeineCache caffeineCache) {
                size = caffeineCache.getNativeCache().estimatedSize();
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("size", size);
            entry.put("hits", stats.hitCount());
            entry.put("misses", stats.missCount());
            entry.put("reads", stats.hitCount() + stats.missCount());
            entry.put("hitRate", stats.hitRate());
            entry.put("evictions", stats.evictionCount());
            caches.put(name, entry);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("instancePort", instanceInfo.getPort());
        data.put("caches", caches);
        return data;
    }

    @GetMapping("/db-stats")
    public Result<Map<String, Object>> dbStats() {
        return Result.success(mySqlMonitorService.snapshot());
    }

    private CacheStats cacheStats(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache instanceof CaffeineCache caffeineCache) {
            return caffeineCache.getNativeCache().stats();
        }
        return CacheStats.empty();
    }

    @PostMapping
    public Result<ContainerView> create(@Valid @RequestBody ContainerCreateRequest request) {
        return Result.success(containerService.create(request));
    }

    @PostMapping("/{containerNo}/check")
    public Result<ContainerCheckResponse> check(@PathVariable String containerNo,
                                                @RequestBody(required = false) ContainerCheckRequest request) {
        return Result.success(containerService.checkDispatch(containerNo, request));
    }

    @PostMapping("/{containerNo}/dispatch")
    public Result<ContainerView> dispatch(@PathVariable String containerNo) {
        return Result.success(containerService.dispatch(containerNo));
    }

    @PostMapping("/{containerNo}/release")
    public Result<ContainerView> release(@PathVariable String containerNo) {
        return Result.success(containerService.release(containerNo));
    }

    @PostMapping("/{containerNo}/status")
    public Result<ContainerView> updateStatus(@PathVariable String containerNo,
                                              @Valid @RequestBody ContainerStatusUpdateRequest request) {
        return Result.success(containerService.updateStatus(containerNo, request.getTargetStatus(),
                request.getExpectedStatus(), request.getYardBay()));
    }

    @PostMapping("/admin/reset")
    public Result<Map<String, Object>> reset() {
        int updated = containerService.resetDemoState();
        return Result.success(Map.of("resetContainers", updated, "instancePort", instanceInfo.getPort()));
    }
}
