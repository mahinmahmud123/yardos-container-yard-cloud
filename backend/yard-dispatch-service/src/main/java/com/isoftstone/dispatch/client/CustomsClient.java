package com.isoftstone.dispatch.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.customs.CustomsCheckRequest;
import com.isoftstone.common.dto.customs.CustomsCheckResponse;
import com.isoftstone.common.dto.customs.CustomsDeclarationView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.Map;

@FeignClient(name = "yard-customs-service", configuration = FeignSupportConfig.class)
public interface CustomsClient {

    @PostMapping("/api/customs/{containerNo}/check")
    Result<CustomsCheckResponse> check(@PathVariable("containerNo") String containerNo,
                                       @RequestBody CustomsCheckRequest request);

    @GetMapping("/api/customs")
    Result<List<CustomsDeclarationView>> list();

    @GetMapping("/api/customs/{containerNo}")
    Result<CustomsDeclarationView> get(@PathVariable("containerNo") String containerNo);

    @PostMapping("/api/customs/admin/reset")
    Result<Map<String, Object>> reset();
}
