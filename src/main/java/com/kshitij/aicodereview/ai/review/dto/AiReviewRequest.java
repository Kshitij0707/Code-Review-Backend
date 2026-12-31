package com.kshitij.aicodereview.ai.review.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AiReviewRequest(
        @NotEmpty List<@Valid SourceFileInput> files,
        List<@Valid StaticIssueInput> staticIssues) {

    public AiReviewRequest {
        files = files == null ? null : List.copyOf(files);
        staticIssues = staticIssues == null ? List.of() : List.copyOf(staticIssues);
    }

    public record SourceFileInput(
            @NotNull String path,
            @NotNull String language,
            @NotNull String content) {
    }

    public record StaticIssueInput(
            String file,
            Integer lineNumber,
            String severity,
            String category,
            String title,
            String description) {
    }
}

