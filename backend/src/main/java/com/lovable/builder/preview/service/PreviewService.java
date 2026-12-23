package com.lovable.builder.preview.service;

import com.lovable.builder.preview.dto.PreviewResponse;

import java.util.List;

public interface PreviewService {
    List<PreviewResponse> listPreviews(Long projectId);

    PreviewResponse startPreview(Long projectId);

    void stopPreview(Long projectId, Long previewId);
}
