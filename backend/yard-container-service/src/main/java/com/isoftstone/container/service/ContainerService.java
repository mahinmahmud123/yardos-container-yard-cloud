package com.isoftstone.container.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.isoftstone.common.domain.Statuses;
import com.isoftstone.common.dto.container.ContainerCheckRequest;
import com.isoftstone.common.dto.container.ContainerCheckResponse;
import com.isoftstone.common.dto.container.ContainerCheckResponse.ContainerCheckResponseBuilder;
import com.isoftstone.common.dto.container.ContainerCreateRequest;
import com.isoftstone.common.dto.container.ContainerStats;
import com.isoftstone.common.dto.container.ContainerView;
import com.isoftstone.common.exception.BizException;
import com.isoftstone.container.config.CacheConfig;
import com.isoftstone.container.config.InstanceInfo;
import com.isoftstone.container.config.YardRuntimeConfig;
import com.isoftstone.container.domain.ContainerInfo;
import com.isoftstone.container.mapper.ContainerInfoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContainerService {

    private final ContainerInfoMapper containerMapper;
    private final ContainerQueryService queryService;
    private final YardRuntimeConfig runtimeConfig;
    private final InstanceInfo instanceInfo;

    public List<ContainerView> search(String status, String keyword) {
        return queryService.search(status, keyword);
    }

    public ContainerView getByNo(String containerNo) {
        ContainerView view = queryService.getByNo(normalize(containerNo));
        if (view == null) {
            throw BizException.notFound("Container " + containerNo + " was not found in the yard inventory");
        }
        return view;
    }

    public List<ContainerView> available() {
        return queryService.available();
    }

    public ContainerStats stats() {
        return queryService.stats(runtimeConfig.getCapacity());
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_BY_NO, CacheConfig.CACHE_AVAILABLE, CacheConfig.CACHE_STATS}, allEntries = true)
    public ContainerView create(ContainerCreateRequest request) {
        String containerNo = normalize(request.getContainerNo());
        if (containerNo == null || containerNo.length() < 6 || containerNo.length() > 20) {
            throw BizException.badRequest("Container number must be 6-20 characters");
        }
        Long existing = containerMapper.selectCount(new LambdaQueryWrapper<ContainerInfo>()
                .eq(ContainerInfo::getContainerNo, containerNo));
        if (existing != null && existing > 0) {
            throw BizException.conflict("Container " + containerNo + " already exists");
        }
        if (request.getWeightKg() > request.getMaxWeightKg()) {
            throw BizException.conflict("Cargo weight exceeds the container maximum gross weight");
        }
        LocalDateTime now = LocalDateTime.now();
        ContainerInfo entity = new ContainerInfo();
        entity.setContainerNo(containerNo);
        entity.setSize(request.getSize().toUpperCase());
        entity.setType(request.getType() == null || request.getType().isBlank() ? "DRY" : request.getType().toUpperCase());
        entity.setWeightKg(request.getWeightKg());
        entity.setMaxWeightKg(request.getMaxWeightKg());
        entity.setYardBay(request.getYardBay().toUpperCase());
        entity.setStatus(Statuses.Container.IN_YARD);
        entity.setOwner(request.getOwner());
        entity.setCargoDescription(request.getCargoDescription());
        entity.setSealNo(request.getSealNo());
        entity.setBookingNo(request.getBookingNo());
        entity.setClearanceMeters(request.getClearanceMeters() == null
                ? BigDecimal.valueOf(runtimeConfig.getMinClearance()) : request.getClearanceMeters());
        entity.setArrivalTime(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        containerMapper.insert(entity);
        log.info("Container {} gated in at bay {}, instance {}", containerNo, entity.getYardBay(), instanceInfo.getPort());
        return queryService.toView(entity);
    }

    /**
     * Ordered state-machine transition with an optimistic guard on the current status.
     */
    @CacheEvict(cacheNames = {CacheConfig.CACHE_BY_NO, CacheConfig.CACHE_AVAILABLE, CacheConfig.CACHE_STATS}, allEntries = true)
    public ContainerView updateStatus(String containerNo, String targetStatus, String expectedStatus, String yardBay) {
        return doTransition(containerNo, targetStatus, expectedStatus, yardBay);
    }

    @CacheEvict(cacheNames = {CacheConfig.CACHE_BY_NO, CacheConfig.CACHE_AVAILABLE, CacheConfig.CACHE_STATS}, allEntries = true)
    public ContainerView dispatch(String containerNo) {
        return doTransition(containerNo, Statuses.Container.DISPATCHED, Statuses.Container.IN_YARD, null);
    }

    @CacheEvict(cacheNames = {CacheConfig.CACHE_BY_NO, CacheConfig.CACHE_AVAILABLE, CacheConfig.CACHE_STATS}, allEntries = true)
    public ContainerView release(String containerNo) {
        return doTransition(containerNo, Statuses.Container.IN_YARD, Statuses.Container.DISPATCHED, null);
    }

    private ContainerView doTransition(String rawContainerNo, String rawTarget, String rawExpected, String yardBay) {
        String containerNo = normalize(rawContainerNo);
        String target = rawTarget == null ? null : rawTarget.trim().toUpperCase();
        if (target == null || !Statuses.Container.ALL.contains(target)) {
            throw BizException.badRequest("Unsupported container status: " + rawTarget);
        }
        ContainerInfo current = containerMapper.selectOne(new LambdaQueryWrapper<ContainerInfo>()
                .eq(ContainerInfo::getContainerNo, containerNo));
        if (current == null) {
            throw BizException.notFound("Container " + containerNo + " does not exist");
        }
        String expected = rawExpected == null || rawExpected.isBlank()
                ? current.getStatus() : rawExpected.trim().toUpperCase();
        if (!expected.equals(current.getStatus())) {
            throw BizException.conflict("Container " + containerNo + " is " + current.getStatus()
                    + ", expected " + expected + ". Refresh and retry.");
        }
        if (!Statuses.Container.targetsOf(current.getStatus()).contains(target)) {
            throw BizException.conflict("Illegal container transition " + current.getStatus() + " -> " + target);
        }
        LocalDateTime now = LocalDateTime.now();
        int version = current.getVersion() == null ? 0 : current.getVersion();
        LambdaUpdateWrapper<ContainerInfo> update = new LambdaUpdateWrapper<ContainerInfo>()
                .eq(ContainerInfo::getId, current.getId())
                .eq(ContainerInfo::getStatus, current.getStatus())
                .eq(ContainerInfo::getVersion, version)
                .set(ContainerInfo::getStatus, target)
                .set(ContainerInfo::getVersion, version + 1)
                .set(ContainerInfo::getUpdatedAt, now);
        if (Statuses.Container.DISPATCHED.equals(target)) {
            update.set(ContainerInfo::getDepartureTime, now);
        }
        if (Statuses.Container.IN_YARD.equals(target)) {
            update.set(ContainerInfo::getArrivalTime, now).set(ContainerInfo::getDepartureTime, null);
        }
        if (yardBay != null && !yardBay.isBlank()) {
            update.set(ContainerInfo::getYardBay, yardBay.trim().toUpperCase());
        }
        int rows = containerMapper.update(null, update);
        if (rows == 0) {
            throw BizException.conflict("Container " + containerNo + " changed concurrently; refresh and retry");
        }
        ContainerInfo updated = containerMapper.selectById(current.getId());
        log.info("Container {} transition {} -> {} on instance {}", containerNo, current.getStatus(), target, instanceInfo.getPort());
        return queryService.toView(updated);
    }

    public ContainerCheckResponse checkDispatch(String rawContainerNo, ContainerCheckRequest request) {
        String containerNo = normalize(rawContainerNo);
        ContainerInfo entity = containerMapper.selectOne(new LambdaQueryWrapper<ContainerInfo>()
                .eq(ContainerInfo::getContainerNo, containerNo));
        double requiredClearance = request == null || request.getRequiredClearance() == null
                ? runtimeConfig.getMinClearance() : request.getRequiredClearance();
        ContainerCheckResponseBuilder builder = ContainerCheckResponse.builder()
                .requiredClearance(requiredClearance)
                .instancePort(instanceInfo.getPort())
                .checkedAt(ContainerQueryService.now());
        if (entity == null) {
            return builder.allowed(false).reasonCode("CONTAINER_NOT_FOUND")
                    .reason("Container " + containerNo + " was not found").build();
        }
        ContainerView view = queryService.toView(entity);
        builder.container(view);
        if (!Statuses.Container.IN_YARD.equals(entity.getStatus())) {
            return builder.allowed(false).reasonCode("CONTAINER_NOT_IN_YARD")
                    .reason("Container " + containerNo + " is " + entity.getStatus() + " and cannot be dispatched")
                    .build();
        }
        if (entity.getWeightKg() != null && entity.getMaxWeightKg() != null
                && entity.getWeightKg() > entity.getMaxWeightKg()) {
            return builder.allowed(false).reasonCode("OVERWEIGHT")
                    .reason("Cargo weight " + entity.getWeightKg() + " kg exceeds max gross "
                            + entity.getMaxWeightKg() + " kg")
                    .weightMarginKg(entity.getMaxWeightKg() - entity.getWeightKg())
                    .build();
        }
        // The yard-clearance rule now lives in yard-customs-service. Dispatch
        // calls customs before this check, so this response only covers the
        // container state machine and the weight limit.
        return builder.allowed(true).reasonCode("OK")
                .reason("Container is cleared for gate-out")
                .weightMarginKg(entity.getMaxWeightKg() == null ? null : entity.getMaxWeightKg() - entity.getWeightKg())
                .build();
    }

    @CacheEvict(cacheNames = {CacheConfig.CACHE_BY_NO, CacheConfig.CACHE_AVAILABLE, CacheConfig.CACHE_STATS}, allEntries = true)
    public int resetDemoState() {
        LocalDateTime now = LocalDateTime.now();
        int updated = containerMapper.update(null, new LambdaUpdateWrapper<ContainerInfo>()
                .ne(ContainerInfo::getStatus, Statuses.Container.IN_YARD)
                .set(ContainerInfo::getStatus, Statuses.Container.IN_YARD)
                .set(ContainerInfo::getDepartureTime, null)
                .set(ContainerInfo::getArrivalTime, now)
                .set(ContainerInfo::getUpdatedAt, now));
        log.info("Reset {} containers to IN_YARD on instance {}", updated, instanceInfo.getPort());
        return updated;
    }

    private String normalize(String containerNo) {
        return containerNo == null ? null : containerNo.trim().toUpperCase();
    }
}
