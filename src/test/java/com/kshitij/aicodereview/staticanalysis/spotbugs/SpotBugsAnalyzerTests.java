package com.kshitij.aicodereview.staticanalysis.spotbugs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpotBugsAnalyzerTests {

    private final SpotBugsAnalyzer analyzer = new SpotBugsAnalyzer();

    @Test
    void skipsJavaSourceWhenNoTrustedBytecodeIsAvailable() {
        SourceFile source = new SourceFile("Sample.java", "Sample.java", "JAVA",
                "class Sample {}", 14, 1);

        AnalysisEngineResult result = analyzer.analyze(List.of(source));

        assertEquals(AnalysisEngineResult.Status.SKIPPED, result.status());
        assertTrue(result.findings().isEmpty());
        assertTrue(result.message().contains("compiled bytecode"));
    }

    @Test
    void skipsWhenNoJavaSourceWasSubmitted() {
        AnalysisEngineResult result = analyzer.analyze(List.of());

        assertEquals(AnalysisEngineResult.Status.SKIPPED, result.status());
        assertTrue(result.message().contains("No Java"));
    }
}

