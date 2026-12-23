package com.lovable.builder.project.service;

import com.lovable.builder.common.error.ForbiddenException;
import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.project.entity.Project;
import com.lovable.builder.project.entity.ProjectMember;
import com.lovable.builder.project.entity.ProjectRole;
import com.lovable.builder.project.repository.ProjectMemberRepository;
import com.lovable.builder.project.repository.ProjectRepository;
import com.lovable.builder.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectAccessService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final CurrentUserService currentUserService;

    public Project requireReadableProject(Long projectId) {
        Project project = projectRepository.findActiveByIdWithOwner(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));

        if (Boolean.TRUE.equals(project.getIsPublic())) {
            return project;
        }

        Optional<Long> currentUserId = currentUserService.getOptionalCurrentUserId();
        if (currentUserId.isEmpty()) {
            throw new ResourceNotFoundException("Project", projectId.toString());
        }

        boolean isMember = projectMemberRepository
                .findByIdProjectIdAndIdUserId(projectId, currentUserId.get())
                .isPresent();
        if (!isMember) {
            throw new ResourceNotFoundException("Project", projectId.toString());
        }
        return project;
    }

    public Project requireMemberProject(Long projectId) {
        Long userId = currentUserService.getCurrentUserId();
        Project project = projectRepository.findActiveByIdWithOwner(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));

        projectMemberRepository.findByIdProjectIdAndIdUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));
        return project;
    }

    public Project requireEditableProject(Long projectId) {
        Long userId = currentUserService.getCurrentUserId();
        Project project = projectRepository.findActiveByIdWithOwner(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));

        ProjectMember member = projectMemberRepository.findByIdProjectIdAndIdUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));

        if (member.getProjectRole() != ProjectRole.OWNER && member.getProjectRole() != ProjectRole.EDITOR) {
            throw new ForbiddenException("Only project OWNER or EDITOR can modify this project");
        }
        return project;
    }

    public Project requireOwnedProject(Long projectId) {
        Long userId = currentUserService.getCurrentUserId();
        Project project = projectRepository.findActiveByIdWithOwner(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));

        ProjectMember member = projectMemberRepository.findByIdProjectIdAndIdUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));

        if (member.getProjectRole() != ProjectRole.OWNER) {
            throw new ForbiddenException("Only project OWNER can perform this action");
        }
        return project;
    }
}
