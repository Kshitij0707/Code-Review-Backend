package com.kshitij.aicodereview.staticanalysis.model;

import java.util.List;

public record AnalysisEngineResult(
        String engine,
        Status status,
        List<AnalysisFinding> findings,
        String message) {

    public AnalysisEngineResult {
        findings = List.copyOf(findings);
    }

    public enum Status {
        SUCCEEDED,
        FAILED,
        SKIPPED
    }
}

