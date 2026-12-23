package com.lovable.builder.file.repository;

import com.lovable.builder.file.entity.ProjectFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProjectFileRepository extends JpaRepository<ProjectFile, Long> {
    List<ProjectFile> findAllByProjectIdOrderByPathAsc(Long projectId);

    Optional<ProjectFile> findByProjectIdAndPath(Long projectId, String path);

    void deleteByProjectIdAndPath(Long projectId, String path);
}
