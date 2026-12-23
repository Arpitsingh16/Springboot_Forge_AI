package com.lovable.builder.preview.controller;

import com.lovable.builder.preview.dto.PreviewResponse;
import com.lovable.builder.preview.service.PreviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/projects/{projectId}/previews")
@RequiredArgsConstructor
@Tag(name = "Previews", description = "Start, list, and stop live project previews")
public class PreviewController {

    private final PreviewService previewService;

    @GetMapping
    @Operation(summary = "List previews for a project (any member)")
    public ResponseEntity<List<PreviewResponse>> listPreviews(@PathVariable Long projectId) {
        return ResponseEntity.ok(previewService.listPreviews(projectId));
    }

    @PostMapping
    @Operation(summary = "Start a preview for a project (OWNER or EDITOR only)")
    public ResponseEntity<PreviewResponse> startPreview(@PathVariable Long projectId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(previewService.startPreview(projectId));
    }

    @DeleteMapping("/{previewId}")
    @Operation(summary = "Terminate a running preview (OWNER or EDITOR only)")
    public ResponseEntity<Void> stopPreview(@PathVariable Long projectId,
                                            @PathVariable Long previewId) {
        previewService.stopPreview(projectId, previewId);
        return ResponseEntity.noContent().build();
    }
}
