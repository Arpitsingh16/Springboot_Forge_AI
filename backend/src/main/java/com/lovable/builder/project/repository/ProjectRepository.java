package com.lovable.builder.project.repository;

import com.lovable.builder.project.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    @Query("""
            SELECT p FROM Project p
            JOIN FETCH p.owner
            WHERE p.deletedAt IS NULL
              AND EXISTS (
                  SELECT 1 FROM ProjectMember pm
                  WHERE pm.id.userId = :userId
                    AND pm.id.projectId = p.id
              )
            ORDER BY p.updatedAt DESC
            """)
    List<Project> findAllAccessibleByUser(@Param("userId") Long userId);

    @Query("""
            SELECT p FROM Project p
            JOIN FETCH p.owner
            WHERE p.id = :projectId
              AND p.deletedAt IS NULL
            """)
    Optional<Project> findActiveByIdWithOwner(@Param("projectId") Long projectId);

    @Query("""
            SELECT COUNT(p) FROM Project p
            WHERE p.owner.id = :ownerId
              AND p.deletedAt IS NULL
            """)
    long countActiveOwnedByUser(@Param("ownerId") Long ownerId);
}
