package com.kshitij.aicodereview.staticanalysis.spotbugs;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding;
import edu.umd.cs.findbugs.BugCollectionBugReporter;
import edu.umd.cs.findbugs.BugInstance;
import edu.umd.cs.findbugs.DetectorFactoryCollection;
import edu.umd.cs.findbugs.FindBugs2;
import edu.umd.cs.findbugs.Project;
import edu.umd.cs.findbugs.SourceLineAnnotation;
import edu.umd.cs.findbugs.config.UserPreferences;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class SpotBugsAnalyzer {

    private static final Logger logger = LoggerFactory.getLogger(SpotBugsAnalyzer.class);
    private static final Pattern PUBLIC_CLASS = Pattern.compile(
            "(?m)\\bpublic\\s+(?:[^{};]*\\s+)?(?:class|record|interface|enum)\\s+([A-Za-z_$][\\w$]*)");

    public AnalysisEngineResult analyze(List<SourceFile> sourceFiles) {
        List<SourceFile> javaFiles = sourceFiles == null ? List.of()
                : sourceFiles.stream()
                        .filter(Objects::nonNull)
                        .filter(file -> "JAVA".equalsIgnoreCase(file.language()))
                        .toList();
        if (javaFiles.isEmpty()) {
            return new AnalysisEngineResult("SPOTBUGS", AnalysisEngineResult.Status.SKIPPED,
                    List.of(), "No Java source files were submitted");
        }

        Path temporaryDirectory = null;
        try {
            temporaryDirectory = Files.createTempDirectory("ai-code-review-spotbugs-");
            Path sourceDirectory = Files.createDirectories(temporaryDirectory.resolve("src"));
            Path classesDirectory = Files.createDirectories(temporaryDirectory.resolve("classes"));
            Map<String, String> originalPaths = new HashMap<>();

            for (int index = 0; index < javaFiles.size(); index++) {
                SourceFile source = javaFiles.get(index);
                if (source.content() == null) {
                    return failed("SpotBugs source preparation failed because Java source content is missing");
                }
                String temporaryName = sourceFileName(source, index);
                Files.writeString(sourceDirectory.resolve(temporaryName), source.content(), StandardCharsets.UTF_8);
                originalPaths.put(temporaryName, source.relativePath());
            }

            CompilationResult compilation = compile(sourceDirectory, classesDirectory, originalPaths);
            if (!compilation.isSuccessful()) {
                return failed(compilation.message());
            }
            return new AnalysisEngineResult("SPOTBUGS", AnalysisEngineResult.Status.SUCCEEDED,
                    runSpotBugs(sourceDirectory, classesDirectory, originalPaths), null);
        } catch (IOException | RuntimeException exception) {
            logger.error("SpotBugs analysis failed", exception);
            return failed("SpotBugs analysis failed");
        } catch (LinkageError error) {
            logger.error("SpotBugs could not initialize in this runtime", error);
            return failed("SpotBugs could not initialize in this runtime");
        } finally {
            deleteTemporaryDirectory(temporaryDirectory);
        }
    }

    private CompilationResult compile(Path sourceDirectory, Path classesDirectory,
                                      Map<String, String> originalPaths) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            return CompilationResult.failed("Java compiler is not available");
        }
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(
                diagnostics, null, StandardCharsets.UTF_8)) {
            List<Path> sources;
            try (Stream<Path> files = Files.walk(sourceDirectory)) {
                sources = files.filter(path -> path.toString().endsWith(".java")).toList();
            }
            if (sources.isEmpty()) {
                return CompilationResult.failed("No Java source files found");
            }
            Iterable<String> options = List.of(
                    "-d", classesDirectory.toAbsolutePath().toString(),
                    "-classpath", System.getProperty("java.class.path", ""),
                    "-encoding", "UTF-8", "-proc:none", "-parameters");
            var units = fileManager.getJavaFileObjectsFromFiles(sources.stream().map(Path::toFile).toList());
            boolean success = compiler.getTask(null, fileManager, diagnostics, options, null, units).call();
            if (!success) {
                StringBuilder message = new StringBuilder("Java compilation failed: ");
                List<Diagnostic<? extends JavaFileObject>> compilerErrors = diagnostics.getDiagnostics().stream()
                        .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
                        .limit(10)
                        .toList();
                List<String> details = new ArrayList<>();
                for (Diagnostic<? extends JavaFileObject> diagnostic : compilerErrors) {
                    String originalPath = null;
                    if (diagnostic.getSource() != null) {
                        String sourceName = Path.of(diagnostic.getSource().toUri()).getFileName().toString();
                        originalPath = originalPaths.getOrDefault(sourceName, sourceName);
                    }
                    long line = diagnostic.getLineNumber() > 0 ? diagnostic.getLineNumber() : -1;
                    details.add((originalPath == null ? "Java source" : originalPath)
                            + (line > 0 ? ":" + line : "")
                            + ": " + diagnostic.getMessage(null));
                }
                if (details.isEmpty()) {
                    details.add("one or more Java source files could not be compiled");
                }
                message.append(String.join("; ", details));
                if (diagnostics.getDiagnostics().size() > compilerErrors.size()) {
                    message.append("; additional compilation errors omitted");
                }
                return CompilationResult.failed(message.toString());
            }
            return CompilationResult.success();
        }
    }

    private List<AnalysisFinding> runSpotBugs(Path sourceDirectory, Path classesDirectory,
                                               Map<String, String> originalPaths) throws IOException {
        Project project = new Project();
        project.addSourceDir(sourceDirectory.toAbsolutePath().toString());
        for (String entry : System.getProperty("java.class.path", "").split(java.io.File.pathSeparator)) {
            if (!entry.isBlank()) {
                project.addAuxClasspathEntry(entry);
            }
        }

        try (Stream<Path> classFiles = Files.walk(classesDirectory)) {
            List<Path> files = classFiles.filter(path -> path.toString().endsWith(".class")).toList();
            if (files.isEmpty()) {
                return List.of();
            }
            for (Path classFile : files) {
                project.addFile(classFile.toAbsolutePath().toString());
            }
        }

        BugCollectionBugReporter reporter = new BugCollectionBugReporter(project);
        reporter.setPriorityThreshold(edu.umd.cs.findbugs.BugReporter.NORMAL);
        List<AnalysisFinding> findings = new ArrayList<>();
        try (FindBugs2 engine = new FindBugs2()) {
            engine.setProject(project);
            engine.setBugReporter(reporter);
            engine.setDetectorFactoryCollection(DetectorFactoryCollection.instance());
            engine.setUserPreferences(UserPreferences.createDefaultUserPreferences());

            engine.execute();
            reporter.finish();
            for (BugInstance bug : reporter.getBugCollection()) {
                findings.add(toFinding(bug, originalPaths));
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("SpotBugs analysis was interrupted", exception);
        }
        return List.copyOf(findings);
    }

    private AnalysisFinding toFinding(BugInstance bug, Map<String, String> originalPaths) {
        SourceLineAnnotation sourceLine = bug.getPrimarySourceLineAnnotation();
        String sourceName = sourceLine == null ? null : sourceLine.getSourceFile();
        String file = null;
        if (sourceName != null) {
            String basename = Path.of(sourceName).getFileName().toString();
            file = originalPaths.getOrDefault(basename, sourceName);
        }
        Integer line = sourceLine == null || sourceLine.getStartLine() <= 0
                ? null : sourceLine.getStartLine();
        String title = bug.getBugPattern() == null
                ? bug.getType() : bug.getBugPattern().getShortDescription();
        String description = bug.getAbridgedMessage();
        if (description == null || description.isBlank()) {
            description = bug.toString();
        }
        String category = bug.getCategoryAbbrev();
        if (category == null || category.isBlank()) {
            category = "BUG_PATTERN";
        }
        return new AnalysisFinding(file, line, severity(bug.getPriority()), category,
                "SPOTBUGS", bug.getType(), title, description);
    }

    private AnalysisFinding.Severity severity(int priority) {
        return switch (priority) {
            case 1 -> AnalysisFinding.Severity.CRITICAL;
            case 2 -> AnalysisFinding.Severity.HIGH;
            case 3 -> AnalysisFinding.Severity.MEDIUM;
            default -> AnalysisFinding.Severity.LOW;
        };
    }

    private String sourceFileName(SourceFile source, int index) {
        Matcher matcher = PUBLIC_CLASS.matcher(source.content() == null ? "" : source.content());
        if (matcher.find()) {
            return matcher.group(1) + ".java";
        }
        String supplied = source.relativePath() == null
                ? "Source" + index + ".java"
                : Path.of(source.relativePath()).getFileName().toString();
        if (supplied.isBlank() || !supplied.endsWith(".java")) {
            supplied = "Source" + index + ".java";
        }
        return "Source" + index + "_" + supplied.replaceAll("[^A-Za-z0-9_$.-]", "_");
    }

    private AnalysisEngineResult failed(String message) {
        return new AnalysisEngineResult("SPOTBUGS", AnalysisEngineResult.Status.FAILED,
                List.of(), message);
    }

    private void deleteTemporaryDirectory(Path directory) {
        if (directory == null) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
            // Cleanup must not change the analysis result.
        }
    }

    private static class CompilationResult {
        private final boolean success;
        private final String message;

        private CompilationResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public static CompilationResult success() {
            return new CompilationResult(true, null);
        }

        public static CompilationResult failed(String message) {
            return new CompilationResult(false, message);
        }

        public boolean isSuccessful() {
            return success;
        }

        public String message() {
            return message;
        }
    }
}
