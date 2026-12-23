package com.lovable.builder.billing.repository;

import com.lovable.builder.billing.entity.Plan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlanRepository extends JpaRepository<Plan, Long> {
    List<Plan> findAllByActiveTrueOrderByPriceCentsAsc();

    Optional<Plan> findByNameIgnoreCase(String name);

    Optional<Plan> findByIdAndActiveTrue(Long id);
}
