package com.kshitij.aicodereview.staticanalysis.checkstyle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class CheckstyleAnalyzerTests {

    private final CheckstyleAnalyzer analyzer = new CheckstyleAnalyzer();

    @Test
    void reportsJavaStyleViolationsWithOriginalPathAndLine() {
        SourceFile source = source("src/main/java/Sample.java", "JAVA",
                "import java.util.*;\nclass Sample { void run() { if (true) return; } }\n");

        AnalysisEngineResult result = analyzer.analyze(List.of(source));

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.status());
        assertFalse(result.findings().isEmpty());
        assertTrue(result.findings().stream().allMatch(finding -> finding.file().equals(source.relativePath())));
        assertTrue(result.findings().stream().anyMatch(finding -> finding.lineNumber() != null));
    }

    @Test
    void skipsWhenNoJavaFilesArePresent() {
        AnalysisEngineResult result = analyzer.analyze(List.of(source("app.py", "PYTHON", "print('ok')")));

        assertEquals(AnalysisEngineResult.Status.SKIPPED, result.status());
        assertTrue(result.findings().isEmpty());
        assertNotNull(result.message());
    }

    private SourceFile source(String path, String language, String content) {
        return new SourceFile(path, path.substring(path.lastIndexOf('/') + 1), language,
                content, content.length(), (int) content.lines().count());
    }
}


