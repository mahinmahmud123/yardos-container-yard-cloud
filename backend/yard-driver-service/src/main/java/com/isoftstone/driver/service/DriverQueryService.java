package com.isoftstone.driver.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.isoftstone.common.domain.Statuses;
import com.isoftstone.common.dto.driver.DriverStats;
import com.isoftstone.common.dto.driver.DriverView;
import com.isoftstone.driver.config.CacheConfig;
import com.isoftstone.driver.config.InstanceInfo;
import com.isoftstone.driver.domain.DriverInfo;
import com.isoftstone.driver.mapper.DriverInfoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DriverQueryService {

    private final DriverInfoMapper driverMapper;
    private final InstanceInfo instanceInfo;

    @Cacheable(cacheNames = CacheConfig.CACHE_BY_CODE, key = "#driverCode.toUpperCase()", unless = "#result == null")
    public DriverView getByCode(String driverCode) {
        return toView(driverMapper.selectOne(new LambdaQueryWrapper<DriverInfo>()
                .eq(DriverInfo::getDriverCode, driverCode.toUpperCase())));
    }

    @Cacheable(cacheNames = CacheConfig.CACHE_AVAILABLE, key = "'available'")
    public List<DriverView> available() {
        return driverMapper.selectList(new LambdaQueryWrapper<DriverInfo>()
                        .eq(DriverInfo::getStatus, Statuses.Driver.AVAILABLE)
                        .ge(DriverInfo::getQualificationExpiry, LocalDate.now())
                        .apply("active_loads < max_loads")
                        .orderByDesc(DriverInfo::getRating))
                .stream().map(this::toView).toList();
    }

    @Cacheable(cacheNames = CacheConfig.CACHE_STATS, key = "'stats'")
    public DriverStats stats() {
        List<DriverInfo> all = driverMapper.selectList(null);
        long available = all.stream().filter(d -> Statuses.Driver.AVAILABLE.equals(d.getStatus())).count();
        long onTrip = all.stream().filter(d -> Statuses.Driver.ON_TRIP.equals(d.getStatus())).count();
        long offDuty = all.stream().filter(d -> Statuses.Driver.OFF_DUTY.equals(d.getStatus())).count();
        long suspended = all.stream().filter(d -> Statuses.Driver.SUSPENDED.equals(d.getStatus())).count();
        long expired = all.stream().filter(d -> d.getQualificationExpiry() != null
                && d.getQualificationExpiry().isBefore(LocalDate.now())).count();
        double avgRating = all.stream()
                .filter(d -> d.getRating() != null)
                .mapToDouble(d -> d.getRating().doubleValue())
                .average().orElse(0.0);
        int capacity = all.stream().mapToInt(d -> d.getMaxLoads() == null ? 0 : d.getMaxLoads()).sum();
        int active = all.stream().mapToInt(d -> d.getActiveLoads() == null ? 0 : d.getActiveLoads()).sum();
        return DriverStats.builder()
                .total(all.size())
                .available(available)
                .onTrip(onTrip)
                .offDuty(offDuty)
                .suspended(suspended)
                .qualificationExpired(expired)
                .averageRating(BigDecimal.valueOf(avgRating).setScale(2, RoundingMode.HALF_UP).doubleValue())
                .totalCapacity(capacity)
                .activeLoads(active)
                .instancePort(instanceInfo.getPort())
                .generatedAt(now())
                .build();
    }

    public List<DriverView> search(String status, String keyword) {
        LambdaQueryWrapper<DriverInfo> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            wrapper.eq(DriverInfo::getStatus, status.toUpperCase());
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim().toUpperCase();
            wrapper.and(w -> w.like(DriverInfo::getDriverCode, k)
                    .or().like(DriverInfo::getName, k)
                    .or().like(DriverInfo::getTruckPlate, k)
                    .or().like(DriverInfo::getLicenseNo, k)
                    .or().like(DriverInfo::getHomeDepot, k));
        }
        wrapper.orderByDesc(DriverInfo::getRating).orderByAsc(DriverInfo::getDriverCode);
        return driverMapper.selectList(wrapper).stream().map(this::toView).toList();
    }

    public DriverView toView(DriverInfo entity) {
        if (entity == null) {
            return null;
        }
        return DriverView.builder()
                .id(entity.getId())
                .driverCode(entity.getDriverCode())
                .name(entity.getName())
                .phone(entity.getPhone())
                .licenseNo(entity.getLicenseNo())
                .licenseClass(entity.getLicenseClass())
                .qualificationExpiry(entity.getQualificationExpiry())
                .status(entity.getStatus())
                .truckPlate(entity.getTruckPlate())
                .truckType(entity.getTruckType())
                .maxLoads(entity.getMaxLoads())
                .activeLoads(entity.getActiveLoads())
                .rating(entity.getRating())
                .totalTrips(entity.getTotalTrips())
                .homeDepot(entity.getHomeDepot())
                .instancePort(instanceInfo.getPort())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    public static String now() {
        return ZonedDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }
}
