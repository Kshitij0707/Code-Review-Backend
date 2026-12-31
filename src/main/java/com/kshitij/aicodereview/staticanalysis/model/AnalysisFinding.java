package com.kshitij.aicodereview.staticanalysis.model;

public record AnalysisFinding(
        String file,
        Integer lineNumber,
        Severity severity,
        String category,
        String source,
        String ruleId,
        String title,
        String description) {

    public enum Severity {
        CRITICAL,
        HIGH,
        MEDIUM,
        LOW,
        INFO
    }
}

