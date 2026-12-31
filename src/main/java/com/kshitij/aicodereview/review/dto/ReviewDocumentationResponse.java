package com.kshitij.aicodereview.review.dto;

import com.kshitij.aicodereview.documentation.model.DocumentationScope;
import java.time.Instant;

public record ReviewDocumentationResponse(
        String file,
        DocumentationScope scope,
        String symbol,
        String format,
        String content,
        Instant createdAt) {
}

