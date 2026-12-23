package com.lovable.builder.billing.dto;

import java.time.Instant;

public record SubscriptionResponse(
        PlanResponse plan,
        String status,
        Instant periodEnd,
        Boolean cancelAtPeriodEnd,
        Long tokensUsedThisCycle
) {
}
