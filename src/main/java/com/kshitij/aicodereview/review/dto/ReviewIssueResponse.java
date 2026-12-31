package com.kshitij.aicodereview.review.dto;

public record ReviewIssueResponse(
        String file,
        Integer lineNumber,
        String severity,
        String category,
        String source,
        String ruleId,
        String title,
        String description,
        String suggestion) {
}

