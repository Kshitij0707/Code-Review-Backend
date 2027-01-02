package com.kshitij.aicodereview.staticanalysis.pmd;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding;
import java.util.ArrayList;
import java.util.List;
import net.sourceforge.pmd.PMDConfiguration;
import net.sourceforge.pmd.PmdAnalysis;
import net.sourceforge.pmd.lang.document.FileId;
import net.sourceforge.pmd.lang.rule.RulePriority;
import net.sourceforge.pmd.reporting.Report;
import net.sourceforge.pmd.reporting.RuleViolation;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class PmdAnalyzer {

    private static final Logger LOG = LoggerFactory.getLogger(PmdAnalyzer.class);

    private static final List<String> RULE_SETS = List.of(
            "category/java/bestpractices.xml",
            "category/java/errorprone.xml");

    public AnalysisEngineResult analyze(List<SourceFile> sourceFiles) {
        List<SourceFile> javaFiles = sourceFiles.stream()
                .filter(file -> "JAVA".equalsIgnoreCase(file.language()))
                .toList();
        if (javaFiles.isEmpty()) {
            return new AnalysisEngineResult("PMD", AnalysisEngineResult.Status.SKIPPED,
                    List.of(), "No Java source files were submitted");
        }

        try {
            PMDConfiguration configuration = new PMDConfiguration();
            configuration.setThreads(1);
            List<AnalysisFinding> findings = new ArrayList<>();
            boolean processingFailed;
            Report report = null;
            try (PmdAnalysis analysis = PmdAnalysis.create(configuration)) {
                for (String ruleSet : RULE_SETS) {
                    analysis.addRuleSet(analysis.newRuleSetLoader().loadFromResource(ruleSet));
                }
                for (SourceFile source : javaFiles) {
                    if (source.content() == null) {
                        throw new IllegalArgumentException("Java source content is missing");
                    }
                    FileId fileId = FileId.fromPathLikeString(source.relativePath());
                    if (!analysis.files().addSourceFile(fileId, source.content())) {
                        throw new IllegalArgumentException("PMD could not accept a Java source file");
                    }
                }

                report = analysis.performAnalysisAndCollectReport();
                for (RuleViolation violation : report.getViolations()) {
                    findings.add(toFinding(violation));
                }
                processingFailed = !report.getProcessingErrors().isEmpty()
                        || !report.getConfigurationErrors().isEmpty();
            }
            if (processingFailed) {
                return new AnalysisEngineResult("PMD", AnalysisEngineResult.Status.FAILED,
                        findings, formatProcessingErrors(report));
            }
            return new AnalysisEngineResult("PMD", AnalysisEngineResult.Status.SUCCEEDED, findings, null);
        } catch (RuntimeException exception) {
            LOG.error("PMD analysis failed", exception);
            String reason = conciseReason(exception.getMessage(), null, exception);
            return new AnalysisEngineResult("PMD", AnalysisEngineResult.Status.FAILED,
                    List.of(), "PMD analysis failed " + reason);

        }
    }

    private AnalysisFinding toFinding(RuleViolation violation) {
        String path = violation.getFileId() == null
                ? null
                : violation.getFileId().getOriginalPath();
        String ruleId = violation.getRule().getName();
        return new AnalysisFinding(
                path,
                violation.getBeginLine() > 0 ? violation.getBeginLine() : null,
                severity(violation.getRule().getPriority()),
                "CODE_SMELL",
                "PMD",
                ruleId,
                ruleId + " finding",
                violation.getDescription());
    }

    private AnalysisFinding.Severity severity(RulePriority priority) {
        return switch (priority.getPriority()) {
            case 1 -> AnalysisFinding.Severity.HIGH;
            case 2 -> AnalysisFinding.Severity.MEDIUM;
            case 3 -> AnalysisFinding.Severity.LOW;
            default -> AnalysisFinding.Severity.INFO;
        };
    }

    private String formatProcessingErrors(Report report) {
        List<String> details = new ArrayList<>();
        for (var error : report.getProcessingErrors()) {
            if (details.size() >= 5) break;
            String file = error.getFileId() == null ? "Java source"
                    : error.getFileId().getOriginalPath();
            String reason = conciseReason(error.getMsg(), error.getDetail(), error.getError());
            details.add(file + " " + reason);
        }
        for (var error : report.getConfigurationErrors()) {
            if (details.size() >= 5) break;
            String rule = error.rule() == null ? "PMD configuration" : error.rule().getName();
            details.add(rule + " " + conciseReason(error.issue(), null, null));
        }
        if (details.isEmpty()) {
            details.add("Java source could not be parsed");
        }
        int total = report.getProcessingErrors().size() + report.getConfigurationErrors().size();
        String message = "PMD could not parse: " + String.join("; ", details);
        if (total > details.size()) {
            message += " (+" + (total - details.size()) + " more)";
        }
        return message;
    }

    private String conciseReason(String message, String detail, Throwable error) {
        String reason = message;
        if (reason == null || reason.isBlank()) {
            reason = detail;
        }
        if (reason == null || reason.isBlank()) {
            reason = error == null ? "Java source parsing failed" : error.getClass().getSimpleName();
        }
        int newline = reason.indexOf('\n');
        if (newline >= 0) {
            reason = reason.substring(0, newline);
        }
        int stackLine = reason.indexOf(" at net.sourceforge.pmd");
        if (stackLine >= 0) {
            reason = reason.substring(0, stackLine);
        }
        reason = reason.replaceAll("\\b(?:[a-z_$][\\w$]*\\.)+[A-Za-z_$][\\w]*(?:Exception|Error):\\s*", "")
                .replaceAll("\\s+", " ").trim();
        if (reason.length() > 240) {
            reason = reason.substring(0, 237) + "...";
        }
        return reason.isBlank() ? "Java source parsing failed" : "- " + reason;
    }
}
