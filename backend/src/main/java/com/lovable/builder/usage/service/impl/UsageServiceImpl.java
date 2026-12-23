package com.lovable.builder.usage.service.impl;

import com.lovable.builder.billing.entity.Plan;
import com.lovable.builder.preview.entity.PreviewStatus;
import com.lovable.builder.preview.repository.PreviewRepository;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.usage.dto.PlanLimitsResponse;
import com.lovable.builder.usage.dto.UsageTodayResponse;
import com.lovable.builder.usage.repository.UsageLogRepository;
import com.lovable.builder.usage.service.QuotaService;
import com.lovable.builder.usage.service.UsageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsageServiceImpl implements UsageService {

    private final CurrentUserService currentUserService;
    private final QuotaService quotaService;
    private final UsageLogRepository usageLogRepository;
    private final PreviewRepository previewRepository;

    @Override
    public UsageTodayResponse getTodayUsage() {
        Long userId = currentUserService.getCurrentUserId();
        Plan plan = quotaService.resolveEffectivePlan(userId);
        Instant startOfDay = Instant.now().truncatedTo(ChronoUnit.DAYS);
        long tokensUsed = usageLogRepository.sumTokensUsedSince(userId, startOfDay);
        long previewsRunning = previewRepository.countActiveByOwnerId(
                userId,
                List.of(PreviewStatus.CREATING, PreviewStatus.RUNNING)
        );
        return new UsageTodayResponse(
                Math.toIntExact(tokensUsed),
                plan.getMaxTokensPerDay(),
                Math.toIntExact(previewsRunning),
                plan.getMaxPreviews()
        );
    }

    @Override
    public PlanLimitsResponse getCurrentLimits() {
        Long userId = currentUserService.getCurrentUserId();
        Plan plan = quotaService.resolveEffectivePlan(userId);
        return new PlanLimitsResponse(
                plan.getName(),
                plan.getMaxTokensPerDay(),
                plan.getMaxProjects(),
                plan.getMaxPreviews(),
                plan.getUnlimitedAi()
        );
    }
}
