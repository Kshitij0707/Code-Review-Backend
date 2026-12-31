package com.kshitij.aicodereview.review.dto;

public record ReviewFileResponse(
        String relativePath,
        String filename,
        String language,
        long fileSize,
        int linesOfCode,
        Integer classCount,
        Integer methodCount,
        Double averageMethodLength,
        Integer cyclomaticComplexity,
        Double maintainabilityIndex) {
}

