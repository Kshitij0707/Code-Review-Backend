package com.kshitij.aicodereview.submission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GitHubRepositoryRequest(
        @NotBlank @Size(max = 500) String repositoryUrl,
        @Size(max = 200) String title) {
}

