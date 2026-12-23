package com.lovable.builder.project.service;

import com.lovable.builder.project.dto.ProjectRequest;
import com.lovable.builder.project.dto.ProjectResponse;
import com.lovable.builder.project.dto.ProjectSummaryResponse;

import java.util.List;

public interface ProjectService {
    List<ProjectSummaryResponse> getUserProjects();

    ProjectResponse getProjectById(Long id);

    ProjectResponse createProject(ProjectRequest request);

    ProjectResponse updateProject(Long id, ProjectRequest request);

    void softDelete(Long id);
}
