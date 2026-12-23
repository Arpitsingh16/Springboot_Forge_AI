package com.lovable.builder.project.service.impl;

import com.lovable.builder.common.error.BadRequestException;
import com.lovable.builder.common.error.ConflictException;
import com.lovable.builder.common.error.ForbiddenException;
import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.project.dto.InviteMemberRequest;
import com.lovable.builder.project.dto.MemberResponse;
import com.lovable.builder.project.dto.UpdateMemberRoleRequest;
import com.lovable.builder.project.entity.Project;
import com.lovable.builder.project.entity.ProjectMember;
import com.lovable.builder.project.entity.ProjectMemberId;
import com.lovable.builder.project.entity.ProjectRole;
import com.lovable.builder.project.mapper.ProjectMemberMapper;
import com.lovable.builder.project.repository.ProjectMemberRepository;
import com.lovable.builder.project.service.ProjectAccessService;
import com.lovable.builder.project.service.ProjectMemberService;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProjectMemberServiceImpl implements ProjectMemberService {

    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final ProjectMemberMapper projectMemberMapper;
    private final ProjectAccessService projectAccessService;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional(readOnly = true)
    public List<MemberResponse> getProjectMembers(Long projectId) {
        projectAccessService.requireMemberProject(projectId);
        return projectMemberRepository.findAllByProjectIdWithUser(projectId).stream()
                .map(projectMemberMapper::toMemberResponse)
                .toList();
    }

    @Override
    @Transactional
    public MemberResponse inviteMember(Long projectId, InviteMemberRequest request) {
        Long currentUserId = currentUserService.getCurrentUserId();
        Project project = projectAccessService.requireOwnedProject(projectId);

        if (request.role() == ProjectRole.OWNER) {
            throw new BadRequestException("Cannot invite a member directly with OWNER role");
        }

        String normalizedEmail = request.username().trim().toLowerCase(Locale.ROOT);
        User invitee = userRepository.findByUsernameIgnoreCaseAndDeletedAtIsNull(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", normalizedEmail));

        if (invitee.getId().equals(currentUserId)) {
            throw new BadRequestException("Cannot invite yourself");
        }

        ProjectMemberId memberId = new ProjectMemberId(projectId, invitee.getId());
        if (projectMemberRepository.existsById(memberId)) {
            throw new ConflictException("User is already a member of this project");
        }

        Instant now = Instant.now();
        ProjectMember member = ProjectMember.builder()
                .id(memberId)
                .project(project)
                .user(invitee)
                .projectRole(request.role())
                .invitedAt(now)
                .acceptedAt(now)
                .build();
        projectMemberRepository.save(member);

        return projectMemberMapper.toMemberResponse(member);
    }

    @Override
    @Transactional
    public MemberResponse updateMemberRole(Long projectId, Long memberId, UpdateMemberRoleRequest request) {
        projectAccessService.requireOwnedProject(projectId);

        if (request.role() == ProjectRole.OWNER) {
            throw new BadRequestException("Ownership cannot be granted through role update");
        }

        ProjectMember member = projectMemberRepository.findByIdProjectIdAndIdUserId(projectId, memberId)
                .orElseThrow(() -> new ResourceNotFoundException("ProjectMember", memberId.toString()));

        if (member.getProjectRole() == ProjectRole.OWNER) {
            long ownerCount = projectMemberRepository.countByIdProjectIdAndProjectRole(projectId, ProjectRole.OWNER);
            if (ownerCount <= 1) {
                throw new BadRequestException("Cannot demote the sole project OWNER");
            }
        }

        member.setProjectRole(request.role());
        projectMemberRepository.save(member);
        return projectMemberMapper.toMemberResponse(member);
    }

    @Override
    @Transactional
    public void removeProjectMember(Long projectId, Long memberId) {
        Long currentUserId = currentUserService.getCurrentUserId();
        Project project = projectAccessService.requireMemberProject(projectId);

        ProjectMember target = projectMemberRepository.findByIdProjectIdAndIdUserId(projectId, memberId)
                .orElseThrow(() -> new ResourceNotFoundException("ProjectMember", memberId.toString()));

        boolean isSelfLeave = currentUserId.equals(memberId);
        if (!isSelfLeave && !project.getOwner().getId().equals(currentUserId)) {
            throw new ForbiddenException("Only project OWNER can remove other members");
        }

        if (target.getProjectRole() == ProjectRole.OWNER) {
            long ownerCount = projectMemberRepository.countByIdProjectIdAndProjectRole(projectId, ProjectRole.OWNER);
            if (ownerCount <= 1) {
                throw new BadRequestException("Cannot remove the sole project OWNER");
            }
        }

        projectMemberRepository.delete(target);
    }
}
