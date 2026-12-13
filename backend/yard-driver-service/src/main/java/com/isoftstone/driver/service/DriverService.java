package com.isoftstone.driver.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.isoftstone.common.domain.Statuses;
import com.isoftstone.common.dto.driver.DriverCheckResponse;
import com.isoftstone.common.dto.driver.DriverStats;
import com.isoftstone.common.dto.driver.DriverView;
import com.isoftstone.common.exception.BizException;
import com.isoftstone.driver.config.CacheConfig;
import com.isoftstone.driver.config.InstanceInfo;
import com.isoftstone.driver.domain.DriverInfo;
import com.isoftstone.driver.mapper.DriverInfoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DriverService {

    private final DriverInfoMapper driverMapper;
    private final DriverQueryService queryService;
    private final InstanceInfo instanceInfo;

    public List<DriverView> search(String status, String keyword) {
        return queryService.search(status, keyword);
    }

    public List<DriverView> available() {
        return queryService.available();
    }

    public DriverStats stats() {
        return queryService.stats();
    }

    public DriverView getByCode(String driverCode) {
        DriverView view = queryService.getByCode(normalize(driverCode));
        if (view == null) {
            throw BizException.notFound("Driver " + driverCode + " was not found");
        }
        return view;
    }

    public DriverCheckResponse checkDispatch(String driverCode) {
        String code = normalize(driverCode);
        DriverInfo entity = driverMapper.selectOne(new LambdaQueryWrapper<DriverInfo>()
                .eq(DriverInfo::getDriverCode, code));
        if (entity == null) {
            return DriverCheckResponse.builder().allowed(false).reasonCode("DRIVER_NOT_FOUND")
                    .reason("Driver " + code + " was not found")
                    .instancePort(instanceInfo.getPort()).checkedAt(DriverQueryService.now()).build();
        }
        DriverView view = queryService.toView(entity);
        if (!Statuses.Driver.AVAILABLE.equals(entity.getStatus())) {
            return DriverCheckResponse.builder().allowed(false).reasonCode("DRIVER_NOT_AVAILABLE")
                    .reason("Driver " + code + " is " + entity.getStatus() + "; only AVAILABLE drivers can be assigned")
                    .driver(view).instancePort(instanceInfo.getPort()).checkedAt(DriverQueryService.now()).build();
        }
        if (entity.getQualificationExpiry() == null || entity.getQualificationExpiry().isBefore(LocalDate.now())) {
            return DriverCheckResponse.builder().allowed(false).reasonCode("QUALIFICATION_EXPIRED")
                    .reason("Driver " + code + " has an expired qualification ("
                            + entity.getQualificationExpiry() + ")")
                    .driver(view).instancePort(instanceInfo.getPort()).checkedAt(DriverQueryService.now()).build();
        }
        if (entity.getActiveLoads() == null || entity.getMaxLoads() == null
                || entity.getActiveLoads() >= entity.getMaxLoads()) {
            return DriverCheckResponse.builder().allowed(false).reasonCode("LOAD_LIMIT_REACHED")
                    .reason("Driver " + code + " has reached the active-load limit ("
                            + entity.getActiveLoads() + "/" + entity.getMaxLoads() + ")")
                    .driver(view).instancePort(instanceInfo.getPort()).checkedAt(DriverQueryService.now()).build();
        }
        return DriverCheckResponse.builder().allowed(true).reasonCode("OK")
                .reason("Driver is qualified and below the active-load limit")
                .driver(view).instancePort(instanceInfo.getPort()).checkedAt(DriverQueryService.now()).build();
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_BY_CODE, CacheConfig.CACHE_AVAILABLE, CacheConfig.CACHE_STATS}, allEntries = true)
    public DriverView assign(String driverCode) {
        String code = normalize(driverCode);
        int rows = driverMapper.assign(code);
        if (rows == 0) {
            DriverCheckResponse check = checkDispatch(code);
            throw BizException.conflict(check.getReason());
        }
        DriverInfo updated = driverMapper.selectOne(new LambdaQueryWrapper<DriverInfo>()
                .eq(DriverInfo::getDriverCode, code));
        log.info("Driver {} claimed for dispatch, activeLoads={}, status={}, instance={}",
                code, updated.getActiveLoads(), updated.getStatus(), instanceInfo.getPort());
        return queryService.toView(updated);
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_BY_CODE, CacheConfig.CACHE_AVAILABLE, CacheConfig.CACHE_STATS}, allEntries = true)
    public DriverView release(String driverCode) {
        String code = normalize(driverCode);
        DriverInfo existing = driverMapper.selectOne(new LambdaQueryWrapper<DriverInfo>()
                .eq(DriverInfo::getDriverCode, code));
        if (existing == null) {
            throw BizException.notFound("Driver " + code + " does not exist");
        }
        driverMapper.release(code);
        DriverInfo updated = driverMapper.selectOne(new LambdaQueryWrapper<DriverInfo>()
                .eq(DriverInfo::getDriverCode, code));
        log.info("Driver {} released, activeLoads={}, status={}, instance={}",
                code, updated.getActiveLoads(), updated.getStatus(), instanceInfo.getPort());
        return queryService.toView(updated);
    }

    @CacheEvict(cacheNames = {CacheConfig.CACHE_BY_CODE, CacheConfig.CACHE_AVAILABLE, CacheConfig.CACHE_STATS}, allEntries = true)
    public DriverView updateStatus(String driverCode, String targetStatus) {
        String code = normalize(driverCode);
        String target = targetStatus == null ? null : targetStatus.trim().toUpperCase();
        if (target == null || !Statuses.Driver.ALL.contains(target)) {
            throw BizException.badRequest("Unsupported driver status: " + targetStatus);
        }
        DriverInfo existing = driverMapper.selectOne(new LambdaQueryWrapper<DriverInfo>()
                .eq(DriverInfo::getDriverCode, code));
        if (existing == null) {
            throw BizException.notFound("Driver " + code + " does not exist");
        }
        int activeLoads = existing.getActiveLoads() == null ? 0 : existing.getActiveLoads();
        if (Statuses.Driver.ON_TRIP.equals(target)) {
            throw BizException.conflict("ON_TRIP is set automatically when a dispatch order claims the driver");
        }
        if ((Statuses.Driver.OFF_DUTY.equals(target) || Statuses.Driver.SUSPENDED.equals(target))
                && activeLoads > 0) {
            throw BizException.conflict("Driver " + code + " still has " + activeLoads
                    + " active load(s); complete or cancel those orders first");
        }
        if (Statuses.Driver.AVAILABLE.equals(target) && activeLoads >= existing.getMaxLoads()) {
            throw BizException.conflict("Driver " + code + " is at the active-load limit and cannot be AVAILABLE");
        }
        int version = existing.getVersion() == null ? 0 : existing.getVersion();
        int rows = driverMapper.update(null, new LambdaUpdateWrapper<DriverInfo>()
                .eq(DriverInfo::getId, existing.getId())
                .eq(DriverInfo::getStatus, existing.getStatus())
                .eq(DriverInfo::getVersion, version)
                .set(DriverInfo::getStatus, target)
                .set(DriverInfo::getVersion, version + 1)
                .set(DriverInfo::getUpdatedAt, LocalDateTime.now()));
        if (rows == 0) {
            throw BizException.conflict("Driver " + code + " changed concurrently; refresh and retry");
        }
        return queryService.toView(driverMapper.selectById(existing.getId()));
    }

    @CacheEvict(cacheNames = {CacheConfig.CACHE_BY_CODE, CacheConfig.CACHE_AVAILABLE, CacheConfig.CACHE_STATS}, allEntries = true)
    public int resetDemoState() {
        int updated = driverMapper.update(null, new LambdaUpdateWrapper<DriverInfo>()
                .set(DriverInfo::getActiveLoads, 0)
                .set(DriverInfo::getStatus, Statuses.Driver.AVAILABLE)
                .set(DriverInfo::getUpdatedAt, LocalDateTime.now()));
        log.info("Reset {} drivers to AVAILABLE on instance {}", updated, instanceInfo.getPort());
        return updated;
    }

    private String normalize(String code) {
        return code == null ? null : code.trim().toUpperCase();
    }
}
