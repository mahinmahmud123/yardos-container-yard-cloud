package com.isoftstone.customs.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.isoftstone.common.domain.Statuses;
import com.isoftstone.common.dto.container.ContainerView;
import com.isoftstone.common.dto.customs.CustomsCheckRequest;
import com.isoftstone.common.dto.customs.CustomsCheckResponse;
import com.isoftstone.common.dto.customs.CustomsDeclarationView;
import com.isoftstone.common.exception.BizException;
import com.isoftstone.customs.client.AuditRecorder;
import com.isoftstone.customs.client.NotificationRecorder;
import com.isoftstone.customs.client.ContainerLookup;
import com.isoftstone.customs.config.CustomsRuntimeConfig;
import com.isoftstone.customs.config.InstanceInfo;
import com.isoftstone.customs.domain.CustomsDeclaration;
import com.isoftstone.customs.mapper.CustomsDeclarationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomsService {

    private static final DateTimeFormatter DECL_TS = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final CustomsDeclarationMapper declarationMapper;
    private final ContainerLookup containerClient;
    private final CustomsRuntimeConfig runtimeConfig;
    private final InstanceInfo instanceInfo;
    private final AuditRecorder auditRecorder;
    private final NotificationRecorder notificationRecorder;

    public List<CustomsDeclarationView> search(String status, String keyword) {
        LambdaQueryWrapper<CustomsDeclaration> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            wrapper.eq(CustomsDeclaration::getStatus, status.trim().toUpperCase());
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim().toUpperCase();
            wrapper.and(w -> w.like(CustomsDeclaration::getContainerNo, k)
                    .or().like(CustomsDeclaration::getDeclarationNo, k)
                    .or().like(CustomsDeclaration::getCustomsOffice, k));
        }
        wrapper.orderByAsc(CustomsDeclaration::getContainerNo);
        return declarationMapper.selectList(wrapper).stream().map(this::toView).toList();
    }

    public CustomsDeclarationView get(String rawContainerNo) {
        String containerNo = normalize(rawContainerNo);
        CustomsDeclaration declaration = find(containerNo);
        if (declaration == null) {
            throw BizException.notFound("Customs declaration for container " + containerNo + " was not found");
        }
        return toView(declaration);
    }

    /**
     * Customs gate check. This service owns the yard-clearance rule that used to
     * live in the container service, so dispatch calls customs before the other
     * eligibility checks.
     */
    public CustomsCheckResponse check(String rawContainerNo, CustomsCheckRequest request) {
        String containerNo = normalize(rawContainerNo);
        CustomsDeclaration declaration = find(containerNo);
        String status = declaration == null ? Statuses.Customs.CLEARED : declaration.getStatus();
        double required = request == null || request.getRequiredClearance() == null
                ? runtimeConfig.getMinClearance() : request.getRequiredClearance();

        CustomsCheckResponse.CustomsCheckResponseBuilder builder = CustomsCheckResponse.builder()
                .containerNo(containerNo)
                .status(status)
                .requiredClearance(required)
                .instancePort(instanceInfo.getPort())
                .checkedAt(LocalDateTime.now().toString());

        if (Statuses.Customs.HOLD.equals(status)) {
            return builder.allowed(false).reasonCode("CUSTOMS_HOLD")
                    .reason("Container " + containerNo + " is on customs HOLD and cannot be dispatched")
                    .build();
        }
        if (Statuses.Customs.INSPECTION.equals(status)) {
            return builder.allowed(false).reasonCode("CUSTOMS_INSPECTION")
                    .reason("Container " + containerNo + " is held for customs INSPECTION")
                    .build();
        }

        ContainerView container;
        try {
            container = containerClient.require(containerNo);
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            throw BizException.unavailable("Customs lookup failed: " + ex.getMessage());
        }

        double actual = container.getClearanceMeters() == null ? 0.0 : container.getClearanceMeters().doubleValue();
        builder.clearanceMeters(actual);
        if (actual < required) {
            return builder.allowed(false).reasonCode("INSUFFICIENT_CLEARANCE")
                    .reason("Yard clearance " + actual + " m is below required " + required + " m")
                    .build();
        }
        return builder.allowed(true).reasonCode("OK")
                .reason("Customs is CLEARED and yard clearance is sufficient")
                .build();
    }

    @Transactional
    public CustomsDeclarationView updateStatus(String rawContainerNo, String rawStatus) {
        String containerNo = normalize(rawContainerNo);
        String status = rawStatus == null ? null : rawStatus.trim().toUpperCase();
        if (status == null || !Statuses.Customs.ALL.contains(status)) {
            throw BizException.badRequest("Unsupported customs status: " + rawStatus);
        }
        LocalDateTime now = LocalDateTime.now();
        CustomsDeclaration declaration = find(containerNo);
        if (declaration == null) {
            declaration = new CustomsDeclaration();
            declaration.setContainerNo(containerNo);
            declaration.setStatus(status);
            declaration.setDeclarationNo("CD-" + now.format(DECL_TS) + "-" + containerNo);
            declaration.setCustomsOffice("Ningbo Beihai");
            declaration.setRemarks("Created by operator");
            declaration.setCheckedAt(now);
            declaration.setCreatedAt(now);
            declaration.setUpdatedAt(now);
            declarationMapper.insert(declaration);
        } else {
            declarationMapper.update(null, new LambdaUpdateWrapper<CustomsDeclaration>()
                    .eq(CustomsDeclaration::getId, declaration.getId())
                    .set(CustomsDeclaration::getStatus, status)
                    .set(CustomsDeclaration::getCheckedAt, now)
                    .set(CustomsDeclaration::getUpdatedAt, now));
            declaration = declarationMapper.selectById(declaration.getId());
        }
        log.info("Customs status for {} changed to {} on instance {}", containerNo, status, instanceInfo.getPort());
        auditRecorder.record("CUSTOMS_STATUS_CHANGED", "DECLARATION", declaration.getDeclarationNo(), "SUCCESS",
                "container=" + containerNo + "; status=" + status);
        if (Statuses.Customs.HOLD.equals(status)) {
            notificationRecorder.record("NOTIFICATION_CUSTOMS_HOLD", Map.of("containerNo", containerNo),
                    "SUPERVISOR", "DECLARATION", declaration.getDeclarationNo(), "system");
        }
        return toView(declaration);
    }

    public Map<String, Object> stats() {
        List<CustomsDeclaration> all = declarationMapper.selectList(null);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", all.size());
        data.put("cleared", all.stream().filter(d -> Statuses.Customs.CLEARED.equals(d.getStatus())).count());
        data.put("hold", all.stream().filter(d -> Statuses.Customs.HOLD.equals(d.getStatus())).count());
        data.put("inspection", all.stream().filter(d -> Statuses.Customs.INSPECTION.equals(d.getStatus())).count());
        data.put("instancePort", instanceInfo.getPort());
        data.put("generatedAt", LocalDateTime.now().toString());
        return data;
    }

    @Transactional
    public int resetDemoState() {
        LocalDateTime now = LocalDateTime.now();
        int cleared = declarationMapper.update(null, new LambdaUpdateWrapper<CustomsDeclaration>()
                .set(CustomsDeclaration::getStatus, Statuses.Customs.CLEARED)
                .set(CustomsDeclaration::getCheckedAt, now)
                .set(CustomsDeclaration::getUpdatedAt, now));
        declarationMapper.update(null, new LambdaUpdateWrapper<CustomsDeclaration>()
                .eq(CustomsDeclaration::getContainerNo, "ONEU5566778")
                .set(CustomsDeclaration::getStatus, Statuses.Customs.HOLD)
                .set(CustomsDeclaration::getUpdatedAt, now));
        declarationMapper.update(null, new LambdaUpdateWrapper<CustomsDeclaration>()
                .eq(CustomsDeclaration::getContainerNo, "EGHU1122334")
                .set(CustomsDeclaration::getStatus, Statuses.Customs.INSPECTION)
                .set(CustomsDeclaration::getUpdatedAt, now));
        log.info("Reset {} customs declarations on instance {}", cleared, instanceInfo.getPort());
        return cleared;
    }

    private CustomsDeclaration find(String containerNo) {
        return declarationMapper.selectOne(new LambdaQueryWrapper<CustomsDeclaration>()
                .eq(CustomsDeclaration::getContainerNo, containerNo));
    }

    private CustomsDeclarationView toView(CustomsDeclaration declaration) {
        return CustomsDeclarationView.builder()
                .id(declaration.getId())
                .containerNo(declaration.getContainerNo())
                .status(declaration.getStatus())
                .declarationNo(declaration.getDeclarationNo())
                .customsOffice(declaration.getCustomsOffice())
                .remarks(declaration.getRemarks())
                .checkedAt(declaration.getCheckedAt())
                .createdAt(declaration.getCreatedAt())
                .updatedAt(declaration.getUpdatedAt())
                .instancePort(instanceInfo.getPort())
                .build();
    }

    private String normalize(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }
}
