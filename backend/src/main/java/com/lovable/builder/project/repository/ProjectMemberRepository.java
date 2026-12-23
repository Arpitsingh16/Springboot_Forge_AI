package com.lovable.builder.project.repository;

import com.lovable.builder.project.entity.ProjectMember;
import com.lovable.builder.project.entity.ProjectMemberId;
import com.lovable.builder.project.entity.ProjectRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMemberId> {

    @Query("""
            SELECT pm FROM ProjectMember pm
            JOIN FETCH pm.user
            WHERE pm.id.projectId = :projectId
            ORDER BY pm.invitedAt ASC
            """)
    List<ProjectMember> findAllByProjectIdWithUser(@Param("projectId") Long projectId);

    Optional<ProjectMember> findByIdProjectIdAndIdUserId(Long projectId, Long userId);

    long countByIdProjectIdAndProjectRole(Long projectId, ProjectRole projectRole);
}
