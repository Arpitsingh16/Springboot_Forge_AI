package com.lovable.builder.project.service.impl;

import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.project.dto.ProjectRequest;
import com.lovable.builder.project.dto.ProjectResponse;
import com.lovable.builder.project.dto.ProjectSummaryResponse;
import com.lovable.builder.project.entity.Project;
import com.lovable.builder.project.entity.ProjectMember;
import com.lovable.builder.project.entity.ProjectMemberId;
import com.lovable.builder.project.entity.ProjectRole;
import com.lovable.builder.project.mapper.ProjectMapper;
import com.lovable.builder.project.repository.ProjectMemberRepository;
import com.lovable.builder.project.repository.ProjectRepository;
import com.lovable.builder.project.service.ProjectAccessService;
import com.lovable.builder.project.service.ProjectService;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.usage.service.QuotaService;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final ProjectMapper projectMapper;
    private final ProjectAccessService projectAccessService;
    private final CurrentUserService currentUserService;
    private final QuotaService quotaService;

    @Override
    @Transactional(readOnly = true)
    public List<ProjectSummaryResponse> getUserProjects() {
        Long userId = currentUserService.getCurrentUserId();
        return projectMapper.toSummaryList(projectRepository.findAllAccessibleByUser(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(Long id) {
        Project project = projectAccessService.requireReadableProject(id);
        return projectMapper.toProjectResponse(project);
    }

    @Override
    @Transactional
    public ProjectResponse createProject(ProjectRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        quotaService.assertCanCreateProject(userId);

        User owner = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));

        Project project = Project.builder()
                .name(request.name().trim())
                .owner(owner)
                .isPublic(Boolean.TRUE.equals(request.isPublic()))
                .build();
        project = projectRepository.save(project);

        Instant now = Instant.now();
        ProjectMember ownerMember = ProjectMember.builder()
                .id(new ProjectMemberId(project.getId(), owner.getId()))
                .project(project)
                .user(owner)
                .projectRole(ProjectRole.OWNER)
                .invitedAt(now)
                .acceptedAt(now)
                .build();
        projectMemberRepository.save(ownerMember);

        return projectMapper.toProjectResponse(project);
    }

    @Override
    @Transactional
    public ProjectResponse updateProject(Long id, ProjectRequest request) {
        Project project = projectAccessService.requireEditableProject(id);
        project.setName(request.name().trim());
        if (request.isPublic() != null) {
            project.setIsPublic(request.isPublic());
        }
        project = projectRepository.save(project);
        return projectMapper.toProjectResponse(project);
    }

    @Override
    @Transactional
    public void softDelete(Long id) {
        Project project = projectAccessService.requireOwnedProject(id);
        project.setDeletedAt(Instant.now());
        projectRepository.save(project);
    }
}
