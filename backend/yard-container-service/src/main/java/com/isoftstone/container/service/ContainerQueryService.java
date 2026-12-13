package com.isoftstone.container.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.isoftstone.common.api.ResultCode;
import com.isoftstone.common.domain.Statuses;
import com.isoftstone.common.dto.container.ContainerStats;
import com.isoftstone.common.dto.container.ContainerView;
import com.isoftstone.container.config.CacheConfig;
import com.isoftstone.container.config.InstanceInfo;
import com.isoftstone.container.domain.ContainerInfo;
import com.isoftstone.container.mapper.ContainerInfoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ContainerQueryService {

    private final ContainerInfoMapper containerMapper;
    private final InstanceInfo instanceInfo;

    @Cacheable(cacheNames = CacheConfig.CACHE_BY_NO, key = "#containerNo.toUpperCase()", unless = "#result == null")
    public ContainerView getByNoCached(String containerNo) {
        return loadByNo(containerNo);
    }

    /**
     * Business reads go straight to H2. With two container instances sharing one
     * file database, a per-instance cache would otherwise serve stale state after
     * the other instance completes a gate-out.
     */
    public ContainerView getByNo(String containerNo) {
        return loadByNo(containerNo);
    }

    private ContainerView loadByNo(String containerNo) {
        ContainerInfo entity = containerMapper.selectOne(new LambdaQueryWrapper<ContainerInfo>()
                .eq(ContainerInfo::getContainerNo, containerNo.toUpperCase()));
        return toView(entity);
    }

    public List<ContainerView> available() {
        return containerMapper.selectList(new LambdaQueryWrapper<ContainerInfo>()
                        .eq(ContainerInfo::getStatus, Statuses.Container.IN_YARD)
                        .orderByAsc(ContainerInfo::getContainerNo))
                .stream().map(this::toView).toList();
    }

    public ContainerStats stats(int capacity) {
        long total = containerMapper.selectCount(null);
        long inYard = countByStatus(Statuses.Container.IN_YARD);
        long reserved = countByStatus(Statuses.Container.RESERVED);
        long dispatched = countByStatus(Statuses.Container.DISPATCHED);
        long maintenance = countByStatus(Statuses.Container.MAINTENANCE);
        int effectiveCapacity = Math.max(capacity, 1);
        double utilization = Math.round(((inYard + reserved) * 10000.0 / effectiveCapacity)) / 100.0;
        return ContainerStats.builder()
                .total(total)
                .inYard(inYard)
                .reserved(reserved)
                .dispatched(dispatched)
                .maintenance(maintenance)
                .availableForDispatch(inYard)
                .capacity(effectiveCapacity)
                .utilizationPct(utilization)
                .instancePort(instanceInfo.getPort())
                .generatedAt(now())
                .build();
    }

    private long countByStatus(String status) {
        return containerMapper.selectCount(new LambdaQueryWrapper<ContainerInfo>()
                .eq(ContainerInfo::getStatus, status));
    }

    public List<ContainerView> search(String status, String keyword) {
        LambdaQueryWrapper<ContainerInfo> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            wrapper.eq(ContainerInfo::getStatus, status.toUpperCase());
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim().toUpperCase();
            wrapper.and(w -> w.like(ContainerInfo::getContainerNo, k)
                    .or().like(ContainerInfo::getYardBay, k)
                    .or().like(ContainerInfo::getOwner, k)
                    .or().like(ContainerInfo::getBookingNo, k));
        }
        wrapper.orderByAsc(ContainerInfo::getContainerNo);
        return containerMapper.selectList(wrapper).stream().map(this::toView).toList();
    }

    public ContainerView toView(ContainerInfo entity) {
        if (entity == null) {
            return null;
        }
        return ContainerView.builder()
                .id(entity.getId())
                .containerNo(entity.getContainerNo())
                .size(entity.getSize())
                .type(entity.getType())
                .weightKg(entity.getWeightKg())
                .maxWeightKg(entity.getMaxWeightKg())
                .yardBay(entity.getYardBay())
                .status(entity.getStatus())
                .owner(entity.getOwner())
                .cargoDescription(entity.getCargoDescription())
                .sealNo(entity.getSealNo())
                .bookingNo(entity.getBookingNo())
                .clearanceMeters(entity.getClearanceMeters())
                .arrivalTime(entity.getArrivalTime())
                .departureTime(entity.getDepartureTime())
                .instancePort(instanceInfo.getPort())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    public static String now() {
        return ZonedDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    public static int notFoundCode() {
        return ResultCode.NOT_FOUND.getCode();
    }
}
