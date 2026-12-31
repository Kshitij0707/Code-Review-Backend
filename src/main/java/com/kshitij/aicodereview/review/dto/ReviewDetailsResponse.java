package com.kshitij.aicodereview.review.dto;

import com.kshitij.aicodereview.review.entity.Review;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReviewDetailsResponse(
        UUID id,
        String title,
        Review.Status status,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        String failureReason,
        String sourceRepositoryUrl,
        String sourceRepositoryOwner,
        String sourceRepositoryName,
        String sourceRepositoryDefaultBranch,
        ComplexityMetrics complexity,
        List<ReviewFileResponse> files,
        List<ReviewIssueResponse> issues,
        List<ReviewEngineResponse> engines,
        List<ReviewDocumentationResponse> documentation) {

    public ReviewDetailsResponse {
        files = List.copyOf(files);
        issues = List.copyOf(issues);
        engines = List.copyOf(engines);
        documentation = List.copyOf(documentation);
    }

    public record ComplexityMetrics(
            int totalFiles,
            int totalLinesOfCode,
            Integer totalClasses,
            Integer totalMethods,
            Double averageMethodLength,
            Integer cyclomaticComplexity,
            Double maintainabilityIndex) {
    }
}

