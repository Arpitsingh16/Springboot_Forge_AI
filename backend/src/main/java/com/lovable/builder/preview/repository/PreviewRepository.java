package com.lovable.builder.preview.repository;

import com.lovable.builder.preview.entity.Preview;
import com.lovable.builder.preview.entity.PreviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PreviewRepository extends JpaRepository<Preview, Long> {
    List<Preview> findAllByProjectIdOrderByCreatedAtDesc(Long projectId);

    Optional<Preview> findByIdAndProjectId(Long id, Long projectId);

    @Query("""
            SELECT COUNT(pr) FROM Preview pr
            WHERE pr.project.owner.id = :ownerId
              AND pr.project.deletedAt IS NULL
              AND pr.status IN :statuses
            """)
    long countActiveByOwnerId(@Param("ownerId") Long ownerId,
                              @Param("statuses") Collection<PreviewStatus> statuses);
}
