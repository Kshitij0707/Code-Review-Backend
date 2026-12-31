package com.kshitij.aicodereview.staticanalysis.model;

import com.kshitij.aicodereview.staticanalysis.javaparser.JavaStructureResult;
import java.util.List;

public record StaticAnalysisResult(List<AnalysisEngineResult> engines, JavaStructureResult javaStructure) {

    public StaticAnalysisResult {
        engines = List.copyOf(engines);
    }

    public List<AnalysisFinding> findings() {
        return engines.stream()
                .flatMap(engine -> engine.findings().stream())
                .toList();
    }
}

