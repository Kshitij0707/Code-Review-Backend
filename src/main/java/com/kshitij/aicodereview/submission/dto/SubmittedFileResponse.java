package com.kshitij.aicodereview.submission.dto;

public record SubmittedFileResponse(
        String relativePath,
        String filename,
        String language,
        long fileSize,
        int linesOfCode) {
}

