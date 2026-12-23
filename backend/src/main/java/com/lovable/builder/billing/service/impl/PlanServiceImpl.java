package com.lovable.builder.billing.service.impl;

import com.lovable.builder.billing.dto.PlanResponse;
import com.lovable.builder.billing.entity.BillingInterval;
import com.lovable.builder.billing.entity.Plan;
import com.lovable.builder.billing.repository.PlanRepository;
import com.lovable.builder.billing.service.PlanService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PlanServiceImpl implements PlanService {

    private final PlanRepository planRepository;

    @Override
    @Transactional(readOnly = true)
    public List<PlanResponse> getAllActivePlans() {
        return planRepository.findAllByActiveTrueOrderByPriceCentsAsc().stream()
                .map(this::toPlanResponse)
                .toList();
    }

    @Override
    public PlanResponse toPlanResponse(Plan plan) {
        return new PlanResponse(
                plan.getId(),
                plan.getName(),
                plan.getMaxProjects(),
                plan.getMaxTokensPerDay(),
                plan.getMaxPreviews(),
                plan.getUnlimitedAi(),
                formatPrice(plan),
                plan.getPriceCents(),
                plan.getCurrency(),
                plan.getBillingInterval().name()
        );
    }

    private String formatPrice(Plan plan) {
        if (plan.getPriceCents() == null || plan.getPriceCents() == 0 || plan.getBillingInterval() == BillingInterval.FREE) {
            return "$0";
        }
        BigDecimal dollars = BigDecimal.valueOf(plan.getPriceCents())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                .stripTrailingZeros();
        String suffix = plan.getBillingInterval() == BillingInterval.YEAR ? "/yr" : "/mo";
        return "$" + dollars.toPlainString() + suffix;
    }
}
