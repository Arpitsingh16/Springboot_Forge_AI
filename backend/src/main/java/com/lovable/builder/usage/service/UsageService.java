package com.lovable.builder.usage.service;

import com.lovable.builder.usage.dto.PlanLimitsResponse;
import com.lovable.builder.usage.dto.UsageTodayResponse;

public interface UsageService {
    UsageTodayResponse getTodayUsage();

    PlanLimitsResponse getCurrentLimits();
}
