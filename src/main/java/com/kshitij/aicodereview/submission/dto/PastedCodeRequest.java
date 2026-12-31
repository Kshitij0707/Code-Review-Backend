package com.kshitij.aicodereview.submission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PastedCodeRequest(
        @Size(max = 200) String title,
        @NotBlank @Size(max = 255) String filename,
        @NotBlank @Size(max = 2097152) String code) {
}

