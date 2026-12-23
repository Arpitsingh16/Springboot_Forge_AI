package com.lovable.builder.preview.runner;

import com.lovable.builder.config.AppProperties;
import com.lovable.builder.preview.entity.Preview;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class SandboxPreviewRunnerAdapter implements PreviewRunnerPort {

    private final AppProperties appProperties;

    @Override
    public LaunchResult startPreview(Long projectId) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        String namespace = "sandbox-preview";
        String podName = "project-" + projectId + "-" + id;
        String previewUrl = appProperties.getPreview().getBaseUrl() + "/" + projectId + "/files/index.html";
        log.info("Started sandbox preview pod={} for projectId={}", podName, projectId);
        return new LaunchResult(namespace, podName, previewUrl);
    }

    @Override
    public void stopPreview(Preview preview) {
        log.info("Stopped sandbox preview id={} pod={}", preview.getId(), preview.getPodName());
    }
}
