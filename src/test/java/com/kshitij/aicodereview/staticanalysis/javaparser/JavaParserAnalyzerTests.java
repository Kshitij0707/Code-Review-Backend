package com.kshitij.aicodereview.staticanalysis.javaparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class JavaParserAnalyzerTests {

    private final JavaParserAnalyzer analyzer = new JavaParserAnalyzer();

    @Test
    void extractsFieldsModifiersNestedTypesAndCallableOwnership() {
        String content = """
                package demo;
                public class Outer {
                    private static final String NAME = "outer";
                    int count, total;
                    Outer() { }
                    void run() { }
                    class Inner {
                        protected long value;
                        Inner() { }
                        void nestedRun() { }
                        interface NestedInterface { }
                        enum NestedEnum { ONE }
                        record NestedRecord(int component) { }
                        @interface NestedAnnotation { }
                    }
                }
                """;

        JavaStructureResult result = analyzer.analyze(List.of(source("src/Outer.java", "JAVA", content)));

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.engine().status());
        assertTrue(result.types().stream().anyMatch(type -> type.qualifiedName().equals("demo.Outer")
                && type.parentType() == null));
        assertTrue(result.types().stream().anyMatch(type -> type.name().equals("Inner")
                && type.parentType().equals("demo.Outer")));
        assertTrue(result.types().stream().anyMatch(type -> type.kind().equals("INTERFACE")));
        assertTrue(result.types().stream().anyMatch(type -> type.kind().equals("ENUM")));
        assertTrue(result.types().stream().anyMatch(type -> type.kind().equals("RECORD")));
        assertTrue(result.types().stream().anyMatch(type -> type.kind().equals("ANNOTATION")));
        assertTrue(result.types().stream().filter(type -> type.name().startsWith("Nested"))
                .allMatch(type -> type.parentType().equals("demo.Outer.Inner")));
        assertEquals(4, result.types().stream().filter(type -> type.name().startsWith("Nested")).count());

        assertEquals(4, result.fields().size());
        var nameField = result.fields().stream().filter(field -> field.name().equals("NAME")).findFirst().orElseThrow();
        assertEquals("String", nameField.type());
        assertEquals(List.of("private", "static", "final"), nameField.modifiers());
        assertNotNull(nameField.lineNumber());
        assertEquals("demo.Outer", nameField.declaringType());
        assertTrue(result.fields().stream().anyMatch(field -> field.name().equals("value")
                && field.declaringType().equals("demo.Outer.Inner")
                && field.modifiers().contains("protected")));

        assertEquals(4, result.callables().size());
        assertEquals(2, result.callables().stream()
                .filter(callable -> callable.kind() == JavaCallableStructure.Kind.CONSTRUCTOR).count());
        assertTrue(result.callables().stream().allMatch(callable -> callable.file().equals("src/Outer.java")
                && callable.signature() != null && callable.lineNumber() != null));
        assertTrue(result.callables().stream().anyMatch(callable -> callable.name().equals("nestedRun")
                && callable.declaringType().equals("demo.Outer.Inner")));
        assertTrue(result.callables().stream().anyMatch(callable -> callable.name().equals("Inner")
                && callable.kind() == JavaCallableStructure.Kind.CONSTRUCTOR
                && callable.declaringType().equals("demo.Outer.Inner")));
        assertEquals(1, result.recordComponents().size());
        assertTrue(result.parseErrors().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> result.fields().clear());
    }

    @Test
    void extractsRecordComponentsSeparatelyFromFields() {
        String content = """
                package demo;
                record Point(int x, String label) {
                    private static final int DIMENSION = 2;
                }
                """;

        JavaStructureResult result = analyzer.analyze(List.of(source("Point.java", "JAVA", content)));

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.engine().status());
        assertEquals(1, result.fields().size());
        assertEquals("DIMENSION", result.fields().getFirst().name());
        assertEquals(2, result.recordComponents().size());
        assertTrue(result.recordComponents().stream().anyMatch(component -> component.name().equals("x")
                && component.type().equals("int") && component.declaringType().equals("demo.Point")));
        assertTrue(result.recordComponents().stream().anyMatch(component -> component.name().equals("label")
                && component.type().equals("String")));
    }

    @Test
    void parsesJava21RecordPatternsAndGuardedSwitchCases() {
        String content = """
                record Point(int x, int y) { }
                class PatternUse {
                    int evaluate(Object value) {
                        if (value instanceof Point(int x, int y)) return x + y;
                        return switch (value) {
                            case String text when !text.isBlank() -> text.length();
                            case Integer number -> number;
                            default -> 0;
                        };
                    }
                }
                """;

        JavaStructureResult result = analyzer.analyze(List.of(source("PatternUse.java", "JAVA", content)));

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.engine().status(), result.engine().message());
        assertEquals(2, result.types().size());
        assertTrue(result.callables().stream().anyMatch(callable -> callable.name().equals("evaluate")));
    }

    @Test
    void reportsMalformedFileAndKeepsStructuresFromValidFiles() {
        JavaStructureResult result = analyzer.analyze(List.of(
                source("src/Valid.java", "JAVA", "package demo; class Valid { int value; }"),
                source("src/Broken.java", "JAVA", "package demo;\nclass Broken {\n  void method( {\n}")));

        assertEquals(AnalysisEngineResult.Status.FAILED, result.engine().status());
        assertEquals(1, result.types().size());
        assertEquals("demo.Valid", result.types().getFirst().qualifiedName());
        assertEquals(1, result.fields().size());
        assertFalse(result.callables().stream().anyMatch(callable -> callable.file().endsWith("Broken.java")));
        assertFalse(result.parseErrors().isEmpty());
        assertTrue(result.parseErrors().stream().allMatch(error -> error.file().equals("src/Broken.java")
                && error.description() != null && !error.description().isBlank()));
        assertTrue(result.parseErrors().stream().anyMatch(error -> error.lineNumber() != null));
        assertNull(result.types().getFirst().parentType());
    }

    @Test
    void ignoresNonJavaFilesAndSkipsWhenNoJavaFilesAreSubmitted() {
        JavaStructureResult result = analyzer.analyze(List.of(
                source("script.py", "PYTHON", "not valid Java !!!"),
                source("web.js", "JAVASCRIPT", "also not Java")));

        assertEquals(AnalysisEngineResult.Status.SKIPPED, result.engine().status());
        assertTrue(result.types().isEmpty());
        assertTrue(result.callables().isEmpty());
        assertTrue(result.fields().isEmpty());
        assertTrue(result.recordComponents().isEmpty());
        assertTrue(result.parseErrors().isEmpty());
    }

    @Test
    void keepsParseErrorWhenJavaSourceContentIsMissing() {
        JavaStructureResult result = analyzer.analyze(List.of(
                new SourceFile("missing.java", "missing.java", "JAVA", null, 0, 0)));

        assertEquals(AnalysisEngineResult.Status.FAILED, result.engine().status());
        assertEquals("missing.java", result.parseErrors().getFirst().file());
        assertNull(result.parseErrors().getFirst().lineNumber());
    }

    @Test
    void preservesOriginalSourcePathsOnEveryStructure() {
        String content = "package demo; record Point(int x) { int y; void move() {} }";

        JavaStructureResult result = analyzer.analyze(List.of(source("repo/src/Point.java", "JAVA", content)));

        assertTrue(result.types().stream().allMatch(type -> type.file().equals("repo/src/Point.java")));
        assertTrue(result.fields().stream().allMatch(field -> field.file().equals("repo/src/Point.java")));
        assertTrue(result.callables().stream().allMatch(callable -> callable.file().equals("repo/src/Point.java")));
        assertTrue(result.recordComponents().stream()
                .allMatch(component -> component.file().equals("repo/src/Point.java")));
    }

    @Test
    void resultCollectionsAreImmutable() {
        JavaStructureResult result = analyzer.analyze(List.of(source("A.java", "JAVA", "class A {}")));

        assertThrows(UnsupportedOperationException.class, () -> result.types().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.callables().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.fields().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.recordComponents().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.parseErrors().clear());
    }

    @Test
    void mixedValidAndNonJavaFilesSucceedUsingOnlyJavaInput() {
        JavaStructureResult result = analyzer.analyze(List.of(
                source("Valid.java", "JAVA", "class Valid {}"),
                source("Broken.txt", "TEXT", "not source")));

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.engine().status());
        assertEquals(1, result.types().size());
        assertTrue(result.parseErrors().isEmpty());
    }

    @Test
    void malformedSingleFileIsFailed() {
        JavaStructureResult result = analyzer.analyze(List.of(
                source("Broken.java", "JAVA", "class {")));

        assertEquals(AnalysisEngineResult.Status.FAILED, result.engine().status());
        assertEquals("Broken.java", result.parseErrors().getFirst().file());
    }

    @Test
    void generatesExactSignaturesForGenericsOverloadsConstructorsArraysAndVarargs() {
        String content = """
                package demo;
                class Service {
                    Service() {}
                    Service(Integer value) {}
                    Optional<String> find(Integer id) { return Optional.empty(); }
                    Optional<String> find(String id) { return Optional.empty(); }
                    String[] values(String[] input) { return input; }
                    void notifyAll(String... messages) {}
                }
                """;

        JavaStructureResult result = analyzer.analyze(List.of(source("Service.java", "JAVA", content)));

        assertTrue(result.callables().stream().anyMatch(callable ->
                callable.signature().equals("Optional<String> find(Integer)")));
        assertTrue(result.callables().stream().anyMatch(callable ->
                callable.signature().equals("Optional<String> find(String)")));
        assertTrue(result.callables().stream().anyMatch(callable ->
                callable.signature().equals("Service()")
                        && callable.kind() == JavaCallableStructure.Kind.CONSTRUCTOR));
        assertTrue(result.callables().stream().anyMatch(callable ->
                callable.signature().equals("Service(Integer)")));
        assertTrue(result.callables().stream().anyMatch(callable ->
                callable.signature().equals("String[] values(String[])")));
        assertTrue(result.callables().stream().anyMatch(callable ->
                callable.signature().equals("void notifyAll(String...)")));
    }

    @Test
    void reportsDetailedParseDiagnosticInEngineMessage() {
        JavaStructureResult result = analyzer.analyze(List.of(
                source("src/Broken.java", "JAVA", "class Broken {\n  void run( {\n}")));

        assertEquals(AnalysisEngineResult.Status.FAILED, result.engine().status());
        assertTrue(result.engine().message().contains("src/Broken.java"));
        assertTrue(result.engine().message().matches("(?s).*([Pp]arse|[Ee]xpected|[Ee]rror).*"));
    }

    private SourceFile source(String path, String language, String content) {
        return new SourceFile(path, path.substring(path.lastIndexOf('/') + 1), language,
                content, content.length(), (int) content.lines().count());
    }
}

