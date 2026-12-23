package com.lovable.builder.usage.repository;

import com.lovable.builder.usage.entity.UsageLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface UsageLogRepository extends JpaRepository<UsageLog, Long> {

    @Query("""
            SELECT COALESCE(SUM(u.tokensUsed), 0)
            FROM UsageLog u
            WHERE u.user.id = :userId
              AND u.createdAt >= :since
            """)
    long sumTokensUsedSince(@Param("userId") Long userId, @Param("since") Instant since);
}
