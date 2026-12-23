package com.lovable.builder.billing.entity;

import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "plans", uniqueConstraints = {
        @UniqueConstraint(name = "uk_plans_name", columnNames = "name"),
        @UniqueConstraint(name = "uk_plans_stripe_price_id", columnNames = "stripe_price_id")
})
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String name;

    @Column(name = "stripe_price_id", length = 128)
    private String stripePriceId;

    @Builder.Default
    @Column(name = "price_cents", nullable = false)
    private Integer priceCents = 0;

    @Builder.Default
    @Column(nullable = false, length = 3)
    private String currency = "USD";

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "billing_interval", nullable = false, length = 16)
    private BillingInterval billingInterval = BillingInterval.MONTH;

    @Column(name = "max_projects", nullable = false)
    private Integer maxProjects;

    @Column(name = "max_tokens_per_day", nullable = false)
    private Integer maxTokensPerDay;

    @Column(name = "max_previews", nullable = false)
    private Integer maxPreviews;

    @Builder.Default
    @Column(name = "unlimited_ai", nullable = false)
    private Boolean unlimitedAi = false;

    @Builder.Default
    @Column(nullable = false)
    private Boolean active = true;
}
