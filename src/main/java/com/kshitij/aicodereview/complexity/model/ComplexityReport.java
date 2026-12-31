package com.kshitij.aicodereview.complexity.model;

import java.util.List;

public record ComplexityReport(
        int totalFiles,
        int totalLinesOfCode,
        Integer totalClasses,
        Integer totalMethods,
        Double averageMethodLength,
        Integer cyclomaticComplexity,
        Double maintainabilityIndex,
        List<FileComplexityMetrics> files) {

    public ComplexityReport {
        files = List.copyOf(files);
    }
}

