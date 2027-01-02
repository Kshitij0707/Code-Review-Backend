package com.kshitij.aicodereview.staticanalysis.pmd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class PmdAnalyzerTests {

    private final PmdAnalyzer analyzer = new PmdAnalyzer();

    @Test
    void reportsJavaFindingsWithRuleIdentityAndLocation() {
        String content = """
                class Sample {
                    void run() {
                        try {
                            System.out.println("value");
                        } catch (Exception ignored) {
                        }
                    }
                }
                """;
        SourceFile source = source("src/main/java/Sample.java", "JAVA", content);

        AnalysisEngineResult result = analyzer.analyze(List.of(source));

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.status(), result.message());
        assertFalse(result.findings().isEmpty());
        assertTrue(result.findings().stream().allMatch(finding -> finding.file().contains("Sample.java")));
        assertTrue(result.findings().stream().anyMatch(finding -> finding.lineNumber() != null));
        assertTrue(result.findings().stream().allMatch(finding -> finding.source().equals("PMD")));
    }

    @Test
    void skipsWhenNoJavaFilesArePresent() {
        AnalysisEngineResult result = analyzer.analyze(List.of(source("app.py", "PYTHON", "print('ok')")));

        assertEquals(AnalysisEngineResult.Status.SKIPPED, result.status());
        assertTrue(result.findings().isEmpty());
        assertNotNull(result.message());
    }

    @Test
    void malformedJavaReturnsConciseFailureWithoutStackTrace() {
        SourceFile source = source("src/BrokenCode.java", "JAVA", """
                public class BrokenCode {
                    public static void main(String[] args) {
                        int count = \"ten\";
                        System.out.println(message)
                    }
                }
                """);

        AnalysisEngineResult result = analyzer.analyze(List.of(source));

        assertEquals(AnalysisEngineResult.Status.FAILED, result.status());
        assertTrue(result.message().contains("BrokenCode.java")
                || result.message().toLowerCase().contains("parse"));
        assertTrue(result.message().length() < 1000);
        assertFalse(result.message().contains("java.base")
                || result.message().contains("at net.sourceforge.pmd"));
    }

    private SourceFile source(String path, String language, String content) {
        return new SourceFile(path, path.substring(path.lastIndexOf('/') + 1), language, content,
                content.length(), (int) content.lines().count());
    }
}

