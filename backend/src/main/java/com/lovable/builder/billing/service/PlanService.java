package com.lovable.builder.billing.service;

import com.lovable.builder.billing.dto.PlanResponse;
import com.lovable.builder.billing.entity.Plan;

import java.util.List;

public interface PlanService {
    List<PlanResponse> getAllActivePlans();

    PlanResponse toPlanResponse(Plan plan);
}
