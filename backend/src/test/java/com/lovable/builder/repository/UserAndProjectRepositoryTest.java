package com.lovable.builder.repository;

import com.lovable.builder.project.entity.Project;
import com.lovable.builder.project.entity.ProjectMember;
import com.lovable.builder.project.entity.ProjectMemberId;
import com.lovable.builder.project.entity.ProjectRole;
import com.lovable.builder.project.repository.ProjectMemberRepository;
import com.lovable.builder.project.repository.ProjectRepository;
import com.lovable.builder.user.entity.SystemRole;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class UserAndProjectRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Test
    void enforcesUniqueUsernameConstraint() {
        userRepository.saveAndFlush(User.builder()
                .username("unique@example.com")
                .password("hash")
                .name("One")
                .systemRole(SystemRole.USER)
                .build());

        assertThatThrownBy(() -> userRepository.saveAndFlush(User.builder()
                .username("unique@example.com")
                .password("hash2")
                .name("Two")
                .systemRole(SystemRole.USER)
                .build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findsAccessibleNonDeletedProjectsForUser() {
        User alice = userRepository.save(User.builder()
                .username("alice@repo.test").password("h").name("Alice").systemRole(SystemRole.USER).build());
        User bob = userRepository.save(User.builder()
                .username("bob@repo.test").password("h").name("Bob").systemRole(SystemRole.USER).build());

        Project active = projectRepository.save(Project.builder()
                .name("Active Site").owner(alice).isPublic(false).build());
        Project deleted = projectRepository.save(Project.builder()
                .name("Deleted Site").owner(alice).isPublic(false).deletedAt(Instant.now()).build());

        projectMemberRepository.save(ProjectMember.builder()
                .id(new ProjectMemberId(active.getId(), alice.getId()))
                .project(active).user(alice).projectRole(ProjectRole.OWNER).invitedAt(Instant.now()).acceptedAt(Instant.now()).build());
        projectMemberRepository.save(ProjectMember.builder()
                .id(new ProjectMemberId(active.getId(), bob.getId()))
                .project(active).user(bob).projectRole(ProjectRole.VIEWER).invitedAt(Instant.now()).acceptedAt(Instant.now()).build());
        projectMemberRepository.save(ProjectMember.builder()
                .id(new ProjectMemberId(deleted.getId(), alice.getId()))
                .project(deleted).user(alice).projectRole(ProjectRole.OWNER).invitedAt(Instant.now()).acceptedAt(Instant.now()).build());

        List<Project> bobProjects = projectRepository.findAllAccessibleByUser(bob.getId());
        assertThat(bobProjects).extracting(Project::getName).containsExactly("Active Site");
        assertThat(projectRepository.countActiveOwnedByUser(alice.getId())).isEqualTo(1L);
        assertThat(projectMemberRepository.findAllByProjectIdWithUser(active.getId())).hasSize(2);
    }
}
