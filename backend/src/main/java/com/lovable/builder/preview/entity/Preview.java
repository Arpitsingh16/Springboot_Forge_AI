package com.lovable.builder.preview.entity;

import com.lovable.builder.project.entity.Project;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "previews", indexes = {
        @Index(name = "idx_previews_project_status", columnList = "project_id, status")
})
public class Preview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(length = 128)
    private String namespace;

    @Column(name = "pod_name", length = 128)
    private String podName;

    @Column(name = "preview_url", length = 512)
    private String previewUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PreviewStatus status;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "terminated_at")
    private Instant terminatedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
