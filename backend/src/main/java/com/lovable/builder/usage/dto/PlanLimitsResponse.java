package com.lovable.builder.usage.dto;

public record PlanLimitsResponse(
        String planName,
        Integer maxTokensPerDay,
        Integer maxProjects,
        Integer maxPreviews,
        Boolean unlimitedAi
) {
}
