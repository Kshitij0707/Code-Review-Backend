package com.kshitij.aicodereview.staticanalysis.checkstyle;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding;
import com.puppycrawl.tools.checkstyle.Checker;
import com.puppycrawl.tools.checkstyle.DefaultConfiguration;
import com.puppycrawl.tools.checkstyle.api.AuditEvent;
import com.puppycrawl.tools.checkstyle.api.AuditListener;
import com.puppycrawl.tools.checkstyle.api.SeverityLevel;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

@Component
public class CheckstyleAnalyzer {

    public AnalysisEngineResult analyze(List<SourceFile> sourceFiles) {
        List<SourceFile> javaFiles = sourceFiles.stream()
                .filter(file -> "JAVA".equalsIgnoreCase(file.language()))
                .toList();
        if (javaFiles.isEmpty()) {
            return new AnalysisEngineResult("CHECKSTYLE", AnalysisEngineResult.Status.SKIPPED,
                    List.of(), "No Java source files were submitted");
        }

        Path temporaryDirectory = null;
        AnalysisEngineResult result;
        try {
            temporaryDirectory = Files.createTempDirectory("ai-code-review-checkstyle-");
            result = analyzeTemporaryFiles(javaFiles, temporaryDirectory);
        } catch (IOException | RuntimeException exception) {
            result = new AnalysisEngineResult("CHECKSTYLE", AnalysisEngineResult.Status.FAILED,
                    List.of(), "Checkstyle could not analyze the submitted Java files");
        }

        if (temporaryDirectory != null) {
            try {
                deleteTemporaryDirectory(temporaryDirectory);
            } catch (IOException exception) {
                return new AnalysisEngineResult("CHECKSTYLE", AnalysisEngineResult.Status.FAILED,
                        result.findings(), "Checkstyle temporary files could not be cleaned up");
            }
        }
        return result;
    }

    private AnalysisEngineResult analyzeTemporaryFiles(List<SourceFile> sourceFiles, Path directory) {
        List<File> files = new ArrayList<>(sourceFiles.size());
        Map<String, String> originalPaths = new HashMap<>();
        try {
            for (int index = 0; index < sourceFiles.size(); index++) {
                SourceFile source = sourceFiles.get(index);
                if (source.content() == null) {
                    throw new IllegalArgumentException("Java source content is missing");
                }
                String temporaryName = "source-" + index + ".java";
                Path temporaryFile = directory.resolve(temporaryName);
                Files.writeString(temporaryFile, source.content(), StandardCharsets.UTF_8);
                files.add(temporaryFile.toFile());
                originalPaths.put(temporaryName, source.relativePath());
            }
        } catch (IOException | RuntimeException exception) {
            return new AnalysisEngineResult("CHECKSTYLE", AnalysisEngineResult.Status.FAILED,
                    List.of(), "Checkstyle source preparation failed");
        }

        FindingListener listener = new FindingListener(originalPaths);
        Checker checker = new Checker();
        try {
            checker.setModuleClassLoader(Checker.class.getClassLoader());
            checker.setCharset(StandardCharsets.UTF_8.name());
            checker.configure(configuration());
            checker.addListener(listener);
            checker.process(files);
            if (listener.failed) {
                return new AnalysisEngineResult("CHECKSTYLE", AnalysisEngineResult.Status.FAILED,
                        listener.findings, listener.failureMessage());
            }
            return new AnalysisEngineResult("CHECKSTYLE", AnalysisEngineResult.Status.SUCCEEDED,
                    listener.findings, null);
        } catch (Exception exception) {
            return new AnalysisEngineResult("CHECKSTYLE", AnalysisEngineResult.Status.FAILED,
                    listener.findings, "Checkstyle analysis failed");
        } finally {
            checker.destroy();
        }
    }

    private DefaultConfiguration configuration() {
        DefaultConfiguration checker = new DefaultConfiguration("Checker");
        DefaultConfiguration treeWalker = new DefaultConfiguration("TreeWalker");
        treeWalker.addChild(new DefaultConfiguration("AvoidStarImport"));
        treeWalker.addChild(new DefaultConfiguration("UnusedImports"));
        treeWalker.addChild(new DefaultConfiguration("NeedBraces"));
        checker.addChild(treeWalker);
        return checker;
    }

    private void deleteTemporaryDirectory(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static class FindingListener implements AuditListener {

        private final Map<String, String> originalPaths;
        private final List<AnalysisFinding> findings = new ArrayList<>();
        private final List<String> failureDetails = new ArrayList<>();
        private boolean failed;

        private FindingListener(Map<String, String> originalPaths) {
            this.originalPaths = originalPaths;
        }

        @Override
        public void auditStarted(AuditEvent event) {
        }

        @Override
        public void auditFinished(AuditEvent event) {
        }

        @Override
        public void fileStarted(AuditEvent event) {
        }

        @Override
        public void fileFinished(AuditEvent event) {
        }

        @Override
        public void addError(AuditEvent event) {
            var violation = event.getViolation();
            String sourceName = violation == null ? event.getSourceName() : violation.getSourceName();
            String ruleId = simpleRuleName(sourceName);
            findings.add(new AnalysisFinding(
                    originalPaths.getOrDefault(new File(event.getFileName()).getName(), event.getFileName()),
                    event.getLine() > 0 ? event.getLine() : null,
                    severity(event.getSeverityLevel()),
                    "CODE_STYLE",
                    "CHECKSTYLE",
                    ruleId,
                    ruleId + " violation",
                    event.getMessage()));
        }

        @Override
        public void addException(AuditEvent event, Throwable throwable) {
            failed = true;
            if (failureDetails.size() >= 10) {
                return;
            }
            String temporaryName = event == null || event.getFileName() == null
                    ? null : new File(event.getFileName()).getName();
            String file = temporaryName == null ? "Java source"
                    : originalPaths.getOrDefault(temporaryName, temporaryName);
            long line = event == null || event.getLine() <= 0 ? -1 : event.getLine();
            String reason = throwable == null
                    ? "parser exception"
                    : throwable.getMessage() == null || throwable.getMessage().isBlank()
                            ? throwable.getClass().getSimpleName()
                            : throwable.getMessage().split("\\R", 2)[0];
            reason = reason.replaceAll("\\b(?:[a-z_$][\\w$]*\\.)+[A-Za-z_$][\\w]*(?:Exception|Error):\\s*", "")
                    .replaceAll("\\s+", " ").trim();
            if (reason.length() > 240) {
                reason = reason.substring(0, 237) + "...";
            }
            failureDetails.add(file + (line > 0 ? ":" + line : "") + ": " + reason);
            findings.add(new AnalysisFinding(file, line > 0 ? (int) line : null,
                    AnalysisFinding.Severity.HIGH, "PARSE_ERROR", "CHECKSTYLE",
                    "ParseException", "Java parsing failed", reason));
        }

        private static String simpleRuleName(String sourceName) {
            if (sourceName == null || sourceName.isBlank()) {
                return "Checkstyle";
            }
            int separator = sourceName.lastIndexOf('.');
            String simpleName = sourceName.substring(separator + 1);
            return simpleName.endsWith("Check")
                    ? simpleName.substring(0, simpleName.length() - "Check".length())
                    : simpleName;
        }

        private static AnalysisFinding.Severity severity(SeverityLevel severity) {
            if (severity == SeverityLevel.ERROR) {
                return AnalysisFinding.Severity.HIGH;
            }
            if (severity == SeverityLevel.WARNING) {
                return AnalysisFinding.Severity.MEDIUM;
            }
            return AnalysisFinding.Severity.INFO;
        }

        public String failureMessage() {
            String message = "Checkstyle could not parse: " + String.join("; ", failureDetails);
            if (findings.size() > failureDetails.size()) {
                message += "; additional parser errors omitted";
            }
            return message;
        }
    }
}
