package com.kshitij.aicodereview.review.service;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.complexity.entity.PersistedFileMetric;
import com.kshitij.aicodereview.complexity.repository.PersistedComplexityReportRepository;
import com.kshitij.aicodereview.complexity.repository.PersistedFileMetricRepository;
import com.kshitij.aicodereview.documentation.repository.GeneratedDocumentationRepository;
import com.kshitij.aicodereview.review.dto.ReviewDetailsResponse;
import com.kshitij.aicodereview.review.dto.ReviewDocumentationResponse;
import com.kshitij.aicodereview.review.dto.ReviewEngineResponse;
import com.kshitij.aicodereview.review.dto.ReviewFileResponse;
import com.kshitij.aicodereview.review.dto.ReviewIssueResponse;
import com.kshitij.aicodereview.review.dto.ReviewStatusResponse;
import com.kshitij.aicodereview.review.dto.ReviewSummaryResponse;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.repository.ReviewEngineExecutionRepository;
import com.kshitij.aicodereview.review.repository.ReviewFileRepository;
import com.kshitij.aicodereview.review.repository.ReviewIssueRepository;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewQueryService {

    private final ReviewRepository reviews;
    private final ReviewFileRepository reviewFiles;
    private final ReviewIssueRepository issues;
    private final ReviewEngineExecutionRepository engineExecutions;
    private final PersistedComplexityReportRepository complexityReports;
    private final PersistedFileMetricRepository fileMetrics;
    private final GeneratedDocumentationRepository documentation;

    public ReviewQueryService(
            ReviewRepository reviews,
            ReviewFileRepository reviewFiles,
            ReviewIssueRepository issues,
            ReviewEngineExecutionRepository engineExecutions,
            PersistedComplexityReportRepository complexityReports,
            PersistedFileMetricRepository fileMetrics,
            GeneratedDocumentationRepository documentation) {
        this.reviews = reviews;
        this.reviewFiles = reviewFiles;
        this.issues = issues;
        this.engineExecutions = engineExecutions;
        this.complexityReports = complexityReports;
        this.fileMetrics = fileMetrics;
        this.documentation = documentation;
    }

    @Transactional(readOnly = true)
    public ReviewStatusResponse status(UUID reviewId, AuthenticatedUser principal) {
        Review review = ownedReview(reviewId, principal);
        return new ReviewStatusResponse(review.getId(), review.getTitle(), review.getStatus(),
                review.getCreatedAt(), review.getStartedAt(), review.getCompletedAt(), review.getFailureReason());
    }

    @Transactional(readOnly = true)
    public Page<ReviewSummaryResponse> history(
            AuthenticatedUser principal, String title, Review.Status status,
            Instant createdAfter, Instant createdBefore, Pageable pageable) {
        String titleFilter = title == null || title.isBlank() ? null : title.trim();
        return reviews.searchOwned(principal.userId(), titleFilter, status, createdAfter, createdBefore, pageable)
                .map(review -> new ReviewSummaryResponse(review.getId(), review.getTitle(), review.getStatus(),
                        review.getCreatedAt(), review.getCompletedAt()));
    }

    @Transactional(readOnly = true)
    public ReviewDetailsResponse details(UUID reviewId, AuthenticatedUser principal) {
        Review review = ownedReview(reviewId, principal);
        Map<UUID, PersistedFileMetric> metrics = fileMetrics.findAllByReviewFile_Review_Id(reviewId).stream()
                .collect(Collectors.toMap(metric -> metric.getReviewFile().getId(), Function.identity()));
        var files = reviewFiles.findAllByReview_Id(reviewId).stream().map(file -> {
            PersistedFileMetric metric = metrics.get(file.getId());
            return new ReviewFileResponse(file.getRelativePath(), file.getFilename(), file.getLanguage(),
                    file.getFileSize(), file.getLinesOfCode(), metric == null ? null : metric.getClassCount(),
                    metric == null ? null : metric.getMethodCount(),
                    metric == null ? null : metric.getAverageMethodLength(),
                    metric == null ? null : metric.getCyclomaticComplexity(),
                    metric == null ? null : metric.getMaintainabilityIndex());
        }).toList();
        var issues = this.issues.findAllByReview_IdOrderBySeverityAscIdAsc(reviewId).stream()
                .map(issue -> new ReviewIssueResponse(issue.getRelativePath(), issue.getLineNumber(),
                        issue.getSeverity(), issue.getCategory(), issue.getSource(), issue.getRuleId(),
                        issue.getTitle(), issue.getDescription(), issue.getSuggestion()))
                .toList();
        var engines = engineExecutions.findAllByReview_IdOrderByStartedAtAsc(reviewId).stream()
                .map(engine -> new ReviewEngineResponse(engine.getEngine(), engine.getStatus(),
                        engine.getMessage(), engine.getStartedAt()))
                .toList();
        var docs = documentation.findAllByReview_IdOrderByCreatedAtAsc(reviewId).stream()
                .map(document -> new ReviewDocumentationResponse(
                        document.getReviewFile() == null ? null : document.getReviewFile().getRelativePath(),
                        document.getScope(), document.getSymbol(), document.getFormat(),
                        document.getContent(), document.getCreatedAt()))
                .toList();
        int totalLinesOfCode = Math.toIntExact(files.stream()
                .mapToLong(ReviewFileResponse::linesOfCode)
                .sum());
        var report = complexityReports.findByReview_Id(reviewId).map(value ->
                new ReviewDetailsResponse.ComplexityMetrics(value.getTotalFiles(), totalLinesOfCode,
                        value.getTotalClasses(), value.getTotalMethods(), value.getAverageMethodLength(),
                        value.getCyclomaticComplexity(), value.getMaintainabilityIndex())).orElse(null);
        return new ReviewDetailsResponse(review.getId(), review.getTitle(), review.getStatus(),
                review.getCreatedAt(), review.getStartedAt(), review.getCompletedAt(), review.getFailureReason(),
                review.getSourceRepositoryUrl(), review.getSourceRepositoryOwner(),
                review.getSourceRepositoryName(), review.getSourceRepositoryDefaultBranch(),
                report, files, issues, engines, docs);
    }

    private Review ownedReview(UUID reviewId, AuthenticatedUser principal) {
        return reviews.findByIdAndUser_Id(reviewId, principal.userId())
                .orElseThrow(() -> new ReviewNotFoundException());
    }
}

