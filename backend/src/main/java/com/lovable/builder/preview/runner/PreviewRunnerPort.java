package com.lovable.builder.preview.runner;

import com.lovable.builder.preview.entity.Preview;

public interface PreviewRunnerPort {
    record LaunchResult(String namespace, String podName, String previewUrl) {
    }

    LaunchResult startPreview(Long projectId);

    void stopPreview(Preview preview);
}
