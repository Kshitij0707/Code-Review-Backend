package com.kshitij.aicodereview.fileprocessing.model;

public record SourceFile(
        String relativePath,
        String originalFilename,
        String language,
        String content,
        long fileSize,
        int lineCount) {
}

