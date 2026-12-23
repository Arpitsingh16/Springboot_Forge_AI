package com.lovable.builder.preview.service.impl;

import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.preview.dto.PreviewResponse;
import com.lovable.builder.preview.entity.Preview;
import com.lovable.builder.preview.entity.PreviewStatus;
import com.lovable.builder.preview.repository.PreviewRepository;
import com.lovable.builder.preview.runner.PreviewRunnerPort;
import com.lovable.builder.preview.service.PreviewService;
import com.lovable.builder.project.entity.Project;
import com.lovable.builder.project.service.ProjectAccessService;
import com.lovable.builder.usage.service.QuotaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PreviewServiceImpl implements PreviewService {

    private final PreviewRepository previewRepository;
    private final ProjectAccessService projectAccessService;
    private final QuotaService quotaService;
    private final PreviewRunnerPort previewRunnerPort;

    @Override
    @Transactional(readOnly = true)
    public List<PreviewResponse> listPreviews(Long projectId) {
        projectAccessService.requireMemberProject(projectId);
        return previewRepository.findAllByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public PreviewResponse startPreview(Long projectId) {
        Project project = projectAccessService.requireEditableProject(projectId);
        quotaService.assertCanStartPreview(project.getOwner().getId());

        PreviewRunnerPort.LaunchResult launched = previewRunnerPort.startPreview(projectId);
        Preview preview = Preview.builder()
                .project(project)
                .namespace(launched.namespace())
                .podName(launched.podName())
                .previewUrl(launched.previewUrl())
                .status(PreviewStatus.RUNNING)
                .startedAt(Instant.now())
                .build();
        preview = previewRepository.save(preview);
        return toResponse(preview);
    }

    @Override
    @Transactional
    public void stopPreview(Long projectId, Long previewId) {
        projectAccessService.requireEditableProject(projectId);
        Preview preview = previewRepository.findByIdAndProjectId(previewId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Preview", previewId.toString()));

        if (preview.getStatus() != PreviewStatus.TERMINATED) {
            previewRunnerPort.stopPreview(preview);
            preview.setStatus(PreviewStatus.TERMINATED);
            preview.setTerminatedAt(Instant.now());
            previewRepository.save(preview);
        }
    }

    private PreviewResponse toResponse(Preview preview) {
        return new PreviewResponse(
                preview.getId(),
                preview.getProject().getId(),
                preview.getPreviewUrl(),
                preview.getStatus(),
                preview.getStartedAt(),
                preview.getTerminatedAt(),
                preview.getCreatedAt()
        );
    }
}
