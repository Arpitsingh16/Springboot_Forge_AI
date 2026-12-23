package com.lovable.builder.billing.repository;

import com.lovable.builder.billing.entity.Subscription;
import com.lovable.builder.billing.entity.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    @Query("""
            SELECT s FROM Subscription s
            JOIN FETCH s.plan
            WHERE s.user.id = :userId
              AND s.status IN :statuses
            ORDER BY s.updatedAt DESC
            """)
    Optional<Subscription> findActiveByUserId(@Param("userId") Long userId,
                                              @Param("statuses") Collection<SubscriptionStatus> statuses);

    Optional<Subscription> findByStripeSubscriptionId(String stripeSubscriptionId);
}
