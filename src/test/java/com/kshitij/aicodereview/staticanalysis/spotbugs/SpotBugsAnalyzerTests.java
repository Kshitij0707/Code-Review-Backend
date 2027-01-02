package com.kshitij.aicodereview.staticanalysis.spotbugs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpotBugsAnalyzerTests {

    private final SpotBugsAnalyzer analyzer = new SpotBugsAnalyzer();

    @Test
    void succeedsAfterCompilingValidJavaSource() {
        SourceFile source = new SourceFile("Sample.java", "Sample.java", "JAVA",
                "class Sample { public void run() { } }", 39, 1);

        AnalysisEngineResult result = analyzer.analyze(List.of(source));

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.status(), result.message());
        assertTrue(result.findings().isEmpty());
        assertNull(result.message());
    }

    @Test
    void failsWhenJavaSourceDoesNotCompile() {
        SourceFile source = new SourceFile("Broken.java", "Broken.java", "JAVA",
                "class Broken {", 14, 1);

        AnalysisEngineResult result = analyzer.analyze(List.of(source));

        assertEquals(AnalysisEngineResult.Status.FAILED, result.status());
        assertTrue(result.findings().isEmpty());
        assertTrue(result.message().contains("Java compilation failed"));
    }

    @Test
    void skipsWhenNoJavaSourceWasSubmitted() {
        AnalysisEngineResult result = analyzer.analyze(List.of());

        assertEquals(AnalysisEngineResult.Status.SKIPPED, result.status());
        assertTrue(result.message().contains("No Java"));
    }

    @Test
    void reportsASpotBugsFindingFromCompiledBytecode() {
        SourceFile source = new SourceFile("src/NullDereference.java", "NullDereference.java", "JAVA",
                "public class NullDereference { public int run() { String value = null; return value.length(); } }",
                100, 1);

        AnalysisEngineResult result = analyzer.analyze(List.of(source));

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.status(), result.message());
        assertTrue(result.findings().stream().anyMatch(finding ->
                "SPOTBUGS".equals(finding.source())
                        && finding.file() != null
                        && finding.file().endsWith("NullDereference.java")));
    }

    @Test
    void reportsConcreteJavaCompilerDiagnostics() {
        String content = """
                public class BrokenCode {
                    public static void main(String[] args) {
                        int count = \"ten\";
                        System.out.println(message)
                        int score;
                        System.out.println(score);
                        sayHello();
                    }
                    public void sayHello() { }
                }
                """;
        SourceFile source = new SourceFile("src/BrokenCode.java", "BrokenCode.java", "JAVA",
                content, content.length(), 10);

        AnalysisEngineResult result = analyzer.analyze(List.of(source));

        assertEquals(AnalysisEngineResult.Status.FAILED, result.status());
        assertTrue(result.message().contains("BrokenCode.java:"));
        assertTrue(result.message().toLowerCase().contains("type")
                || result.message().toLowerCase().contains("symbol")
                || result.message().toLowerCase().contains("expected"));
    }
}
