package com.lovable.builder.billing.dto;

public record PlanResponse(
        Long id,
        String name,
        Integer maxProjects,
        Integer maxTokensPerDay,
        Integer maxPreviews,
        Boolean unlimitedAi,
        String price,
        Integer priceCents,
        String currency,
        String billingInterval
) {
}
