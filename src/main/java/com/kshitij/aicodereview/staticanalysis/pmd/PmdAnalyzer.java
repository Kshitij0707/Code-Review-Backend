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

@Component
public class PmdAnalyzer {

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

                Report report = analysis.performAnalysisAndCollectReport();
                for (RuleViolation violation : report.getViolations()) {
                    findings.add(toFinding(violation));
                }
                processingFailed = !report.getProcessingErrors().isEmpty()
                        || !report.getConfigurationErrors().isEmpty();
            }
            if (processingFailed) {
                return new AnalysisEngineResult("PMD", AnalysisEngineResult.Status.FAILED,
                        findings, "PMD could not analyze one or more Java files");
            }
            return new AnalysisEngineResult("PMD", AnalysisEngineResult.Status.SUCCEEDED, findings, null);
        } catch (RuntimeException exception) {
            return new AnalysisEngineResult("PMD", AnalysisEngineResult.Status.FAILED,
                    List.of(), "PMD analysis failed");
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
}

