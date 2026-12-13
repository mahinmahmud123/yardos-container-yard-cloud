package com.isoftstone.dispatch.web;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.dispatch.DashboardSummary;
import com.isoftstone.dispatch.service.DispatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DispatchService dispatchService;

    @GetMapping("/summary")
    public Result<DashboardSummary> summary() {
        return Result.success(dispatchService.dashboard());
    }
}
