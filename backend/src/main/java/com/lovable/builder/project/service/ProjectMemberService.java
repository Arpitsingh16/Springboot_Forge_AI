package com.lovable.builder.project.service;

import com.lovable.builder.project.dto.InviteMemberRequest;
import com.lovable.builder.project.dto.MemberResponse;
import com.lovable.builder.project.dto.UpdateMemberRoleRequest;

import java.util.List;

public interface ProjectMemberService {
    List<MemberResponse> getProjectMembers(Long projectId);

    MemberResponse inviteMember(Long projectId, InviteMemberRequest request);

    MemberResponse updateMemberRole(Long projectId, Long memberId, UpdateMemberRoleRequest request);

    void removeProjectMember(Long projectId, Long memberId);
}
