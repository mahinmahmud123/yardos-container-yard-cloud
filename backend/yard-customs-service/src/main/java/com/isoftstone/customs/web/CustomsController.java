package com.isoftstone.customs.web;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.customs.CustomsCheckRequest;
import com.isoftstone.common.dto.customs.CustomsCheckResponse;
import com.isoftstone.common.dto.customs.CustomsDeclarationView;
import com.isoftstone.customs.config.InstanceInfo;
import com.isoftstone.customs.service.CustomsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
@RequestMapping("/api/customs")
@RequiredArgsConstructor
public class CustomsController {

    private final CustomsService customsService;
    private final InstanceInfo instanceInfo;

    @GetMapping
    public Result<List<CustomsDeclarationView>> list(@RequestParam(required = false) String status,
                                                     @RequestParam(required = false) String keyword) {
        return Result.success(customsService.search(status, keyword));
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.success(customsService.stats());
    }

    @GetMapping("/instance")
    public Result<Map<String, Object>> instance() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "yard-customs-service");
        data.put("instanceId", instanceInfo.instanceId());
        data.put("port", instanceInfo.getPort());
        data.put("timestamp", Instant.now().toString());
        return Result.success(data);
    }

    @GetMapping("/{containerNo}")
    public Result<CustomsDeclarationView> get(@PathVariable String containerNo) {
        return Result.success(customsService.get(containerNo));
    }

    @PostMapping("/{containerNo}/check")
    public Result<CustomsCheckResponse> check(@PathVariable String containerNo,
                                              @RequestBody(required = false) CustomsCheckRequest request) {
        return Result.success(customsService.check(containerNo, request));
    }

    @PostMapping("/{containerNo}/status")
    public Result<CustomsDeclarationView> updateStatus(@PathVariable String containerNo,
                                                       @RequestParam String status) {
        return Result.success(customsService.updateStatus(containerNo, status));
    }

    @PostMapping("/admin/reset")
    public Result<Map<String, Object>> reset() {
        int reset = customsService.resetDemoState();
        return Result.success(Map.of("resetDeclarations", reset, "instancePort", instanceInfo.getPort()));
    }
}
