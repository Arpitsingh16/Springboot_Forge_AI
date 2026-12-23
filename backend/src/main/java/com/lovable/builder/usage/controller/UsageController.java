package com.lovable.builder.usage.controller;

import com.lovable.builder.usage.dto.PlanLimitsResponse;
import com.lovable.builder.usage.dto.UsageTodayResponse;
import com.lovable.builder.usage.service.UsageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/usage")
@RequiredArgsConstructor
@Tag(name = "Usage & Quotas", description = "Daily AI token consumption and effective plan limits")
public class UsageController {

    private final UsageService usageService;

    @GetMapping("/today")
    @Operation(summary = "Get today's token and preview usage for the authenticated user")
    public ResponseEntity<UsageTodayResponse> getTodayUsage() {
        return ResponseEntity.ok(usageService.getTodayUsage());
    }

    @GetMapping("/limits")
    @Operation(summary = "Get the effective subscription plan limits for the authenticated user")
    public ResponseEntity<PlanLimitsResponse> getPlanLimits() {
        return ResponseEntity.ok(usageService.getCurrentLimits());
    }
}
