package com.kshitij.aicodereview.report.model;

import java.util.Locale;

public enum ReportFormat {
    PDF("pdf", "application/pdf"),
    HTML("html", "text/html"),
    MARKDOWN("markdown", "text/markdown");

    private final String extension;
    private final String contentType;

    ReportFormat(String extension, String contentType) {
        this.extension = extension;
        this.contentType = contentType;
    }

    public String extension() {
        return extension;
    }

    public String contentType() {
        return contentType;
    }

    public static ReportFormat parse(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Report format is required");
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "pdf" -> PDF;
            case "html" -> HTML;
            case "markdown" -> MARKDOWN;
            default -> throw new IllegalArgumentException("Unsupported report format");
        };
    }
}

