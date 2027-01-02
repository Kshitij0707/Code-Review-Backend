package com.kshitij.aicodereview.review.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.kshitij.aicodereview.complexity.model.ComplexityReport;
import com.kshitij.aicodereview.complexity.model.FileComplexityMetrics;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReviewResultPersistenceServiceTests {

    @Test
    void marksCppOnlyComplexityAsSkipped() {
        var cpp = metric("main.cpp", "CPP", null);
        var report = report(List.of(cpp));

        var execution = ReviewResultPersistenceService.complexityExecution(report);

        assertEquals(AnalysisEngineResult.Status.SKIPPED, execution.status());
        assertEquals("No Java source files were submitted", execution.message());
    }

    @Test
    void marksBrokenJavaAsFailed() {
        var java = metric("Broken.java", "JAVA", null);
        var report = report(List.of(java));

        var execution = ReviewResultPersistenceService.complexityExecution(report);

        assertEquals(AnalysisEngineResult.Status.FAILED, execution.status());
        assertEquals("Java complexity unavailable: Broken.java - unavailable", execution.message());
    }

    @Test
    void marksMixedLanguageAnalysisSucceededWithUnavailableDetails() {
        var java = metric("A.java", "JAVA", 1);
        var cpp = metric("main.cpp", "CPP", null);
        var report = report(List.of(java, cpp));

        var execution = ReviewResultPersistenceService.complexityExecution(report);

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, execution.status());
        assertNotNull(execution.message());
    }

    @Test
    void marksOnlySuccessfulJavaAnalysisWithoutMessage() {
        var java = metric("A.java", "JAVA", 1);
        var report = report(List.of(java));

        var execution = ReviewResultPersistenceService.complexityExecution(report);

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, execution.status());
        assertNull(execution.message());
    }

    private ComplexityReport report(List<FileComplexityMetrics> files) {
        return new ComplexityReport(files.size(), 0, null, null, null, null, null, files);
    }

    private FileComplexityMetrics metric(String file, String language, Integer cyclomatic) {
        if (cyclomatic == null) {
            return new FileComplexityMetrics(file, language, 0, null, null, null, null, null, "unavailable");
        }
        return new FileComplexityMetrics(file, language, 0, 1, 1, 1.0, cyclomatic, null, null);
    }
}
