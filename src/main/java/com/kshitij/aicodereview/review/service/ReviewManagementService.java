package com.kshitij.aicodereview.review.service;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.complexity.repository.PersistedComplexityReportRepository;
import com.kshitij.aicodereview.complexity.repository.PersistedFileMetricRepository;
import com.kshitij.aicodereview.documentation.repository.GeneratedDocumentationRepository;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.event.ReviewDeletedEvent;
import com.kshitij.aicodereview.review.repository.ReviewEngineExecutionRepository;
import com.kshitij.aicodereview.review.repository.ReviewFileRepository;
import com.kshitij.aicodereview.review.repository.ReviewIssueRepository;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewManagementService {

    private final ReviewRepository reviews;
    private final ReviewIssueRepository issues;
    private final ReviewEngineExecutionRepository engineExecutions;
    private final GeneratedDocumentationRepository documentation;
    private final PersistedComplexityReportRepository complexityReports;
    private final PersistedFileMetricRepository fileMetrics;
    private final ReviewFileRepository reviewFiles;
    private final ApplicationEventPublisher events;

    public ReviewManagementService(
            ReviewRepository reviews,
            ReviewIssueRepository issues,
            ReviewEngineExecutionRepository engineExecutions,
            GeneratedDocumentationRepository documentation,
            PersistedComplexityReportRepository complexityReports,
            PersistedFileMetricRepository fileMetrics,
            ReviewFileRepository reviewFiles,
            ApplicationEventPublisher events) {
        this.reviews = reviews;
        this.issues = issues;
        this.engineExecutions = engineExecutions;
        this.documentation = documentation;
        this.complexityReports = complexityReports;
        this.fileMetrics = fileMetrics;
        this.reviewFiles = reviewFiles;
        this.events = events;
    }

    @Transactional
    public void delete(UUID reviewId, AuthenticatedUser principal) {
        Review review = reviews.findByIdForUpdate(reviewId)
                .filter(value -> value.getUser().getId().equals(principal.userId()))
                .orElseThrow(ReviewNotFoundException::new);
        if (review.getStatus() == Review.Status.PROCESSING) {
            throw new ReviewStateConflictException("A review cannot be deleted while processing");
        }

        Path stagingDirectory = review.getSourceStagingPath() == null
                ? null : Path.of(review.getSourceStagingPath());
        issues.deleteAllForReview(reviewId);
        engineExecutions.deleteAllForReview(reviewId);
        documentation.deleteAllForReview(reviewId);
        complexityReports.deleteAllForReview(reviewId);
        fileMetrics.deleteAllForReview(reviewId);
        reviewFiles.deleteAllForReview(reviewId);
        reviews.delete(review);
        events.publishEvent(new ReviewDeletedEvent(reviewId, stagingDirectory));
    }
}

