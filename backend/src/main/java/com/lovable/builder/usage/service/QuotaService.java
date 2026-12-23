package com.lovable.builder.usage.service;

import com.lovable.builder.billing.entity.Plan;
import com.lovable.builder.billing.repository.PlanRepository;
import com.lovable.builder.billing.repository.SubscriptionRepository;
import com.lovable.builder.billing.service.impl.SubscriptionServiceImpl;
import com.lovable.builder.common.error.QuotaExceededException;
import com.lovable.builder.preview.entity.PreviewStatus;
import com.lovable.builder.preview.repository.PreviewRepository;
import com.lovable.builder.project.repository.ProjectRepository;
import com.lovable.builder.usage.repository.UsageLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuotaService {

    private static final List<PreviewStatus> ACTIVE_PREVIEW_STATUSES = List.of(
            PreviewStatus.CREATING,
            PreviewStatus.RUNNING
    );

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final ProjectRepository projectRepository;
    private final UsageLogRepository usageLogRepository;
    private final PreviewRepository previewRepository;

    public Plan resolveEffectivePlan(Long userId) {
        return subscriptionRepository.findActiveByUserId(userId, SubscriptionServiceImpl.ACTIVE_STATUSES)
                .map(sub -> sub.getPlan())
                .orElseGet(() -> planRepository.findByNameIgnoreCase("Free")
                        .orElseGet(() -> Plan.builder()
                                .name("Free")
                                .maxProjects(3)
                                .maxTokensPerDay(25_000)
                                .maxPreviews(1)
                                .unlimitedAi(false)
                                .active(true)
                                .build()));
    }

    public void assertCanCreateProject(Long userId) {
        Plan plan = resolveEffectivePlan(userId);
        long currentCount = projectRepository.countActiveOwnedByUser(userId);
        if (currentCount >= plan.getMaxProjects()) {
            throw new QuotaExceededException(
                    "Project limit reached (" + plan.getMaxProjects() + ") for plan " + plan.getName());
        }
    }

    public void assertCanConsumeTokens(Long userId) {
        Plan plan = resolveEffectivePlan(userId);
        if (Boolean.TRUE.equals(plan.getUnlimitedAi())) {
            return;
        }
        Instant startOfDay = Instant.now().truncatedTo(ChronoUnit.DAYS);
        long usedToday = usageLogRepository.sumTokensUsedSince(userId, startOfDay);
        if (usedToday >= plan.getMaxTokensPerDay()) {
            throw new QuotaExceededException(
                    "Daily AI token limit reached (" + plan.getMaxTokensPerDay() + ") for plan " + plan.getName());
        }
    }

    public void assertCanStartPreview(Long ownerId) {
        Plan plan = resolveEffectivePlan(ownerId);
        long activePreviews = previewRepository.countActiveByOwnerId(ownerId, ACTIVE_PREVIEW_STATUSES);
        if (activePreviews >= plan.getMaxPreviews()) {
            throw new QuotaExceededException(
                    "Active preview limit reached (" + plan.getMaxPreviews() + ") for plan " + plan.getName());
        }
    }
}
