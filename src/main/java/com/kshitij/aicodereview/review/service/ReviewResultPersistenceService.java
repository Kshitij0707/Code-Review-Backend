package com.kshitij.aicodereview.review.service;

import com.kshitij.aicodereview.ai.review.model.AiReviewFinding;
import com.kshitij.aicodereview.complexity.entity.PersistedComplexityReport;
import com.kshitij.aicodereview.complexity.entity.PersistedFileMetric;
import com.kshitij.aicodereview.complexity.model.ComplexityReport;
import com.kshitij.aicodereview.complexity.repository.PersistedComplexityReportRepository;
import com.kshitij.aicodereview.complexity.repository.PersistedFileMetricRepository;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.entity.ReviewEngineExecution;
import com.kshitij.aicodereview.review.entity.ReviewFile;
import com.kshitij.aicodereview.review.entity.ReviewIssue;
import com.kshitij.aicodereview.review.repository.ReviewEngineExecutionRepository;
import com.kshitij.aicodereview.review.repository.ReviewFileRepository;
import com.kshitij.aicodereview.review.repository.ReviewIssueRepository;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding;
import com.kshitij.aicodereview.staticanalysis.model.StaticAnalysisResult;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewResultPersistenceService {

    private final ReviewRepository reviews;
    private final ReviewFileRepository reviewFiles;
    private final ReviewIssueRepository issues;
    private final ReviewEngineExecutionRepository engineExecutions;
    private final PersistedComplexityReportRepository complexityReports;
    private final PersistedFileMetricRepository fileMetrics;

    public ReviewResultPersistenceService(
            ReviewRepository reviews,
            ReviewFileRepository reviewFiles,
            ReviewIssueRepository issues,
            ReviewEngineExecutionRepository engineExecutions,
            PersistedComplexityReportRepository complexityReports,
            PersistedFileMetricRepository fileMetrics) {
        this.reviews = reviews;
        this.reviewFiles = reviewFiles;
        this.issues = issues;
        this.engineExecutions = engineExecutions;
        this.complexityReports = complexityReports;
        this.fileMetrics = fileMetrics;
    }

    @Transactional
    public void persistStaticAndComplexity(UUID reviewId, StaticAnalysisResult analysis, ComplexityReport complexity) {
        Review review = reviews.findById(reviewId).orElseThrow();
        Map<String, ReviewFile> files = reviewFiles.findAllByReview_Id(reviewId).stream()
                .collect(Collectors.toMap(ReviewFile::getRelativePath, Function.identity()));
        List<ReviewIssue> findings = analysis.findings().stream()
                .map(finding -> toIssue(review, files, finding)).toList();
        issues.saveAll(findings);
        engineExecutions.saveAll(analysis.engines().stream()
                .map(engine -> new ReviewEngineExecution(review, engine.engine(), engine.status(), engine.message()))
                .toList());
        ComplexityExecution complexityExecution = complexityExecution(complexity);
        engineExecutions.save(new ReviewEngineExecution(
                review, "COMPLEXITY", complexityExecution.status(), complexityExecution.message()));

        complexityReports.save(new PersistedComplexityReport(review, complexity.totalFiles(),
                complexity.totalLinesOfCode(), complexity.totalClasses(), complexity.totalMethods(),
                complexity.averageMethodLength(), complexity.cyclomaticComplexity(), complexity.maintainabilityIndex()));
        List<PersistedFileMetric> metrics = complexity.files().stream()
                .map(metric -> {
                    ReviewFile reviewFile = files.get(metric.file());
                    if (reviewFile == null) {
                        throw new IllegalStateException("Complexity metric references an unsubmitted review file");
                    }
                    return new PersistedFileMetric(reviewFile, metric.linesOfCode(), metric.classCount(),
                            metric.methodCount(), metric.averageMethodLength(), metric.cyclomaticComplexity(),
                            metric.maintainabilityIndex());
                }).toList();
        fileMetrics.saveAll(metrics);
    }

    @Transactional
    public void persistAiFindings(UUID reviewId, List<AiReviewFinding> aiFindings) {
        Review review = reviews.findById(reviewId).orElseThrow();
        Map<String, ReviewFile> files = reviewFiles.findAllByReview_Id(reviewId).stream()
                .collect(Collectors.toMap(ReviewFile::getRelativePath, Function.identity()));
        issues.saveAll(aiFindings.stream().map(finding -> new ReviewIssue(
                review, files.get(finding.file()), finding.file(), finding.lineNumber(),
                finding.severity().name(), finding.category().name(), "AI", null,
                finding.title(), finding.description(), finding.suggestion())).toList());
    }

    @Transactional
    public void recordExecution(UUID reviewId, String engine, AnalysisEngineResult.Status status, String message) {
        Review review = reviews.findById(reviewId).orElseThrow();
        engineExecutions.save(new ReviewEngineExecution(review, engine, status, message));
    }

    private ReviewIssue toIssue(Review review, Map<String, ReviewFile> files, AnalysisFinding finding) {
        return new ReviewIssue(review, files.get(finding.file()), finding.file(), finding.lineNumber(),
                finding.severity().name(), finding.category(), finding.source(), finding.ruleId(),
                finding.title(), finding.description(), null);
    }

    static ComplexityExecution complexityExecution(ComplexityReport complexity) {
        if (complexity == null || complexity.files().isEmpty()) {
            return new ComplexityExecution(AnalysisEngineResult.Status.SKIPPED,
                    "No Java source files were submitted");
        }

        var javaFiles = complexity.files().stream()
                .filter(metric -> "JAVA".equalsIgnoreCase(metric.language()))
                .toList();
        if (javaFiles.isEmpty()) {
            return new ComplexityExecution(AnalysisEngineResult.Status.SKIPPED,
                    "No Java source files were submitted");
        }

        long successfulJavaFiles = javaFiles.stream()
                .filter(metric -> metric.classCount() != null
                        && metric.methodCount() != null
                        && metric.cyclomaticComplexity() != null)
                .count();
        if (successfulJavaFiles == 0) {
            var failedJavaFiles = javaFiles.stream()
                    .filter(metric -> metric.classCount() == null)
                    .limit(3)
                    .toList();
            if (failedJavaFiles.isEmpty()) {
                return new ComplexityExecution(AnalysisEngineResult.Status.FAILED,
                        "Java complexity metrics could not be analyzed");
            }
            String details = failedJavaFiles.stream()
                    .map(metric -> metric.file() + (metric.analysisError() == null
                            ? " - metrics unavailable"
                            : " - " + conciseComplexityError(metric.analysisError())))
                    .collect(Collectors.joining("; "));
            if (javaFiles.size() > failedJavaFiles.size()) {
                details += " (+" + (javaFiles.size() - failedJavaFiles.size()) + " more)";
            }
            return new ComplexityExecution(AnalysisEngineResult.Status.FAILED,
                    "Java complexity unavailable: " + details);
        }

        long unavailableFiles = complexity.files().stream()
                .filter(metric -> !"JAVA".equalsIgnoreCase(metric.language())
                        || metric.classCount() == null
                        || metric.methodCount() == null
                        || metric.cyclomaticComplexity() == null)
                .count();
        if (unavailableFiles > 0) {
            return new ComplexityExecution(AnalysisEngineResult.Status.SUCCEEDED,
                    "Complexity metrics were unavailable for " + unavailableFiles
                            + (unavailableFiles == 1 ? " file" : " files"));
        }
        return new ComplexityExecution(AnalysisEngineResult.Status.SUCCEEDED, null);
    }

    private static String conciseComplexityError(String error) {
        if (error == null || error.isBlank()) {
            return "Java parsing failed";
        }
        String reason = error.split("\\R", 2)[0]
                .replaceAll("\\b(?:[a-z_$][\\w$]*\\.)+[A-Za-z_$][\\w]*(?:Exception|Error):\\s*", "")
                .replaceAll("\\s+", " ").trim();
        if (reason.length() > 160) {
            reason = reason.substring(0, 157) + "...";
        }
        return reason.isBlank() ? "Java parsing failed" : reason;
    }

    record ComplexityExecution(AnalysisEngineResult.Status status, String message) {
    }
}
