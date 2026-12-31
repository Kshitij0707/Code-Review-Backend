package com.kshitij.aicodereview.ai.review.model;

public record AiReviewFinding(
        String file,
        Integer lineNumber,
        Severity severity,
        Category category,
        String title,
        String description,
        String suggestion) {

    public enum Severity {
        CRITICAL,
        HIGH,
        MEDIUM,
        LOW,
        INFO
    }

    public enum Category {
        BUG,
        CODE_SMELL,
        SECURITY,
        PERFORMANCE,
        READABILITY,
        REFACTORING,
        MAINTAINABILITY,
        OTHER
    }
}
