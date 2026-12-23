package com.lovable.builder.project.mapper;

import com.lovable.builder.project.dto.MemberResponse;
import com.lovable.builder.project.entity.ProjectMember;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ProjectMemberMapper {

    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "username", source = "user.username")
    @Mapping(target = "name", source = "user.name")
    MemberResponse toMemberResponse(ProjectMember projectMember);
}
