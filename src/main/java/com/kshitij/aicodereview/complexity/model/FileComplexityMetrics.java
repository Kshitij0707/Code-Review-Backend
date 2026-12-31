package com.kshitij.aicodereview.complexity.model;

public record FileComplexityMetrics(
        String file,
        String language,
        int linesOfCode,
        Integer classCount,
        Integer methodCount,
        Double averageMethodLength,
        Integer cyclomaticComplexity,
        Double maintainabilityIndex,
        String analysisError) {
}

