package com.lovable.builder.project.mapper;

import com.lovable.builder.project.dto.ProjectResponse;
import com.lovable.builder.project.dto.ProjectSummaryResponse;
import com.lovable.builder.project.entity.Project;
import com.lovable.builder.user.mapper.UserMapper;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring", uses = UserMapper.class)
public interface ProjectMapper {

    ProjectResponse toProjectResponse(Project project);

    @Mapping(target = "projectName", source = "name")
    ProjectSummaryResponse toProjectSummaryResponse(Project project);

    List<ProjectSummaryResponse> toSummaryList(List<Project> projects);
}
