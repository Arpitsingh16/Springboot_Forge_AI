package com.lovable.builder.project.service.impl;

import com.lovable.builder.common.error.BadRequestException;
import com.lovable.builder.common.error.ForbiddenException;
import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.project.dto.InviteMemberRequest;
import com.lovable.builder.project.dto.UpdateMemberRoleRequest;
import com.lovable.builder.project.entity.Project;
import com.lovable.builder.project.entity.ProjectMember;
import com.lovable.builder.project.entity.ProjectMemberId;
import com.lovable.builder.project.entity.ProjectRole;
import com.lovable.builder.project.mapper.ProjectMemberMapper;
import com.lovable.builder.project.repository.ProjectMemberRepository;
import com.lovable.builder.project.service.ProjectAccessService;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectMemberServiceImplTest {

    @Mock
    private ProjectMemberRepository projectMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProjectMemberMapper projectMemberMapper;
    @Mock
    private ProjectAccessService projectAccessService;
    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private ProjectMemberServiceImpl service;

    @Test
    void inviteMemberRejectsOwnerRole() {
        when(currentUserService.getCurrentUserId()).thenReturn(1L);
        when(projectAccessService.requireOwnedProject(10L)).thenReturn(Project.builder().id(10L).build());

        assertThatThrownBy(() -> service.inviteMember(10L, new InviteMemberRequest("bob@example.com", ProjectRole.OWNER)))
                .isInstanceOf(BadRequestException.class);
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void updateMemberRoleRejectsDemotingSoleOwner() {
        ProjectMember ownerMember = ProjectMember.builder()
                .id(new ProjectMemberId(10L, 1L))
                .projectRole(ProjectRole.OWNER)
                .build();

        when(projectAccessService.requireOwnedProject(10L)).thenReturn(Project.builder().id(10L).build());
        when(projectMemberRepository.findByIdProjectIdAndIdUserId(10L, 1L)).thenReturn(Optional.of(ownerMember));
        when(projectMemberRepository.countByIdProjectIdAndProjectRole(10L, ProjectRole.OWNER)).thenReturn(1L);

        assertThatThrownBy(() -> service.updateMemberRole(10L, 1L, new UpdateMemberRoleRequest(ProjectRole.EDITOR)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void removeMemberForbidsViewerRemovingOtherUser() {
        User owner = User.builder().id(1L).build();
        Project project = Project.builder().id(10L).owner(owner).build();
        ProjectMember target = ProjectMember.builder()
                .id(new ProjectMemberId(10L, 3L))
                .projectRole(ProjectRole.EDITOR)
                .build();

        when(currentUserService.getCurrentUserId()).thenReturn(2L);
        when(projectAccessService.requireMemberProject(10L)).thenReturn(project);
        when(projectMemberRepository.findByIdProjectIdAndIdUserId(10L, 3L)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> service.removeProjectMember(10L, 3L))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void inviteMemberThrowsNotFoundForMissingUser() {
        when(currentUserService.getCurrentUserId()).thenReturn(1L);
        when(projectAccessService.requireOwnedProject(10L)).thenReturn(Project.builder().id(10L).build());
        when(userRepository.findByUsernameIgnoreCaseAndDeletedAtIsNull("ghost@example.com"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.inviteMember(10L, new InviteMemberRequest("ghost@example.com", ProjectRole.VIEWER)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
