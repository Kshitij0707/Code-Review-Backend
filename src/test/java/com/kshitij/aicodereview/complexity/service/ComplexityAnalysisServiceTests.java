package com.kshitij.aicodereview.complexity.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import java.util.List;
import org.junit.jupiter.api.Test;

class ComplexityAnalysisServiceTests {

    private final ComplexityAnalysisService service = new ComplexityAnalysisService();

    @Test
    void calculatesJavaMetricsAndCyclomaticDecisionPoints() {
        String content = """
                // included comment-only line
                class Metrics {
                    void calculate(boolean a, boolean b) {
                        if (a && b) { }
                        for (;;) { break; }
                        while (a) { break; }
                        do { } while (a);
                        try { } catch (RuntimeException exception) { }
                        int value = a ? 1 : 0;
                        switch (value) {
                            case 1: break;
                            case 2: break;
                            default: break;
                        }
                    }
                }
                """;

        var report = service.analyze(List.of(source("src/Metrics.java", "JAVA", content)));

        assertEquals(1, report.totalFiles());
        assertEquals(16, report.totalLinesOfCode());
        assertEquals(1, report.totalClasses());
        assertEquals(1, report.totalMethods());
        assertEquals(10, report.cyclomaticComplexity());
        assertEquals(10, report.files().getFirst().cyclomaticComplexity());
        assertEquals(13.0, report.averageMethodLength());
        assertNull(report.maintainabilityIndex());
        assertNull(report.files().getFirst().analysisError());
    }

    @Test
    void countsNestedTypesAndMethodsButExcludesConstructorsFromMethodCount() {
        var report = service.analyze(List.of(source("Types.java", "JAVA",
                "class Outer { Outer() {} void one() {} class Inner { void two() {} } }")));

        assertEquals(2, report.totalClasses());
        assertEquals(2, report.totalMethods());
        assertEquals(2, report.cyclomaticComplexity());
    }

    @Test
    void reportsBasicMetricsAndUnavailableParserMetricsForOtherLanguages() {
        var report = service.analyze(List.of(source("src/app.py", "PYTHON",
                "# counted comment\n\nprint('hello')\n")));

        assertEquals(1, report.totalFiles());
        assertEquals(3, report.totalLinesOfCode());
        assertEquals(3, report.files().getFirst().linesOfCode());
        assertNull(report.totalClasses());
        assertNull(report.totalMethods());
        assertNull(report.cyclomaticComplexity());
        assertNull(report.files().getFirst().methodCount());
        assertEquals("No parser is available for this language", report.files().getFirst().analysisError());
    }

    @Test
    void preservesJavaMetricsPerFileButMarksProjectParserTotalsUnavailableWhenMixed() {
        var report = service.analyze(List.of(
                source("A.java", "JAVA", "class A { void run() {} }"),
                source("b.py", "PYTHON", "print('ok')")));

        assertEquals(1, report.totalClasses());
        assertEquals(1, report.totalMethods());
        assertEquals(1, report.cyclomaticComplexity());
        assertEquals(1.0, report.averageMethodLength());
        assertEquals(1, report.files().getFirst().classCount());
        assertEquals(1, report.files().getFirst().methodCount());
        assertNull(report.files().getLast().classCount());
    }

    @Test
    void aggregatesMultipleJavaFilesAndExcludesHtmlUsingWeightedMethodAverage() {
        String oneLongMethod = """
                class A {
                    void longMethod() {
                        if (true) { }
                    }
                }
                """;
        String threeShortMethods = "class B { void one() {} void two() {} void three() {} }";
        var report = service.analyze(List.of(
                source("A.java", "JAVA", oneLongMethod),
                source("B.java", "JAVA", threeShortMethods),
                source("index.html", "HTML", "<html><body>page</body></html>")));

        assertEquals(2, report.totalClasses());
        assertEquals(4, report.totalMethods());
        assertEquals(5, report.cyclomaticComplexity());
        assertEquals(1.5, report.averageMethodLength());
        assertEquals(1, report.files().get(0).classCount());
        assertEquals(1, report.files().get(0).methodCount());
        assertEquals(3, report.files().get(1).methodCount());
        assertNull(report.files().get(2).classCount());
        assertNull(report.files().get(2).methodCount());
        assertNull(report.files().get(2).cyclomaticComplexity());
        assertNull(report.maintainabilityIndex());
    }

    @Test
    void successfulJavaFileWithoutMethodsContributesZeroCountsAndNoAverage() {
        var report = service.analyze(List.of(source("Empty.java", "JAVA", "class Empty {}")));

        assertEquals(1, report.totalClasses());
        assertEquals(0, report.totalMethods());
        assertEquals(0, report.cyclomaticComplexity());
        assertNull(report.averageMethodLength());
        assertNull(report.maintainabilityIndex());
    }

    @Test
    void keepsSuccessfulJavaTotalsWhenOtherJavaFilesFailToParse() {
        String validJava = "class Valid { void run() { if (true) { } } }";
        var report = service.analyze(List.of(
                source("Valid.java", "JAVA", validJava),
                source("Broken.java", "JAVA", "class {"),
                source("index.html", "HTML", "<html></html>")));

        assertEquals(1, report.totalClasses());
        assertEquals(1, report.totalMethods());
        assertEquals(2, report.cyclomaticComplexity());
        assertEquals(1.0, report.averageMethodLength());
        assertNull(report.files().get(1).classCount());
        assertNull(report.files().get(1).methodCount());
        assertNull(report.files().get(1).cyclomaticComplexity());
        org.junit.jupiter.api.Assertions.assertFalse(report.files().get(1).analysisError().isBlank());
    }

    @Test
    void leavesComplexityTotalsUnavailableWhenNoJavaFileCanBeAnalyzed() {
        var report = service.analyze(List.of(
                source("index.html", "HTML", "<html></html>"),
                source("Broken.java", "JAVA", "class {")));

        assertNull(report.totalClasses());
        assertNull(report.totalMethods());
        assertNull(report.cyclomaticComplexity());
        assertNull(report.averageMethodLength());
        assertNull(report.maintainabilityIndex());
    }

    @Test
    void invalidJavaKeepsLineMetricsAndReportsParserError() {
        var report = service.analyze(List.of(source("Broken.java", "JAVA", "class {")));

        assertEquals(1, report.totalLinesOfCode());
        assertNull(report.files().getFirst().classCount());
        assertNull(report.files().getFirst().cyclomaticComplexity());
        org.junit.jupiter.api.Assertions.assertFalse(report.files().getFirst().analysisError().isBlank());
    }

    @Test
    void emptyInputProducesEmptyImmutableReport() {
        var report = service.analyze(List.of());

        assertEquals(0, report.totalFiles());
        assertEquals(0, report.totalLinesOfCode());
        assertNull(report.totalClasses());
        assertNull(report.totalMethods());
        assertNull(report.averageMethodLength());
        assertNull(report.cyclomaticComplexity());
        assertNull(report.maintainabilityIndex());
        assertThrows(UnsupportedOperationException.class, () -> report.files().clear());
    }

    @Test
    void countsPhysicalLinesIncludingBlankLinesWithoutTrailingNewlineForFileAndReview() {
        String content = String.join("\n", List.of(
                "public class Main {",
                "    public static void main(String[] args) {",
                "",
                "        int a = 1;",
                "",
                "        int b = 2;",
                "        System.out.println(a + b);",
                "",
                "        if (a < b) {",
                "            System.out.println(\"less\");",
                "        }",
                "",
                "        for (int i = 0; i < 3; i++) {",
                "            System.out.println(i);",
                "        }",
                "",
                "    }",
                "    // helper methods",
                "    private static int add(int left, int right) {",
                "        return left + right;",
                "    }",
                "",
                "    private static void log(String message) {",
                "        System.out.println(message);",
                "    }",
                "    private static final String LABEL = \"demo\";",
                "}",
                "// end",
                "// physical LOC includes this line"));

        var report = service.analyze(List.of(source("Main.java", "JAVA", content)));

        assertEquals(29, content.split("\\R", -1).length);
        assertEquals(6, content.lines().filter(String::isBlank).count());
        assertEquals(23, content.lines().filter(line -> !line.isBlank()).count());
        assertEquals(29, report.files().getFirst().linesOfCode());
        assertEquals(29, report.totalLinesOfCode());
    }

    @Test
    void emptyAndWhitespaceOnlyFilesUsePhysicalLineCounts() {
        var report = service.analyze(List.of(
                source("Empty.java", "JAVA", ""),
                source("Whitespace.java", "JAVA", " \n\t")));

        assertEquals(2, report.totalFiles());
        assertEquals(2, report.totalLinesOfCode());
        assertEquals(0, report.files().get(0).linesOfCode());
        assertEquals(2, report.files().get(1).linesOfCode());
    }

    private SourceFile source(String path, String language, String content) {
        return new SourceFile(path, path.substring(path.lastIndexOf('/') + 1), language,
                content, content.length(), (int) content.lines().count());
    }
}


