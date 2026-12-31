package com.kshitij.aicodereview.review.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.kshitij.aicodereview.user.entity.User;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class ReviewManagementServiceTests {

    @Mock private ReviewRepository reviews;
    @Mock private ReviewIssueRepository issues;
    @Mock private ReviewEngineExecutionRepository executions;
    @Mock private GeneratedDocumentationRepository documentation;
    @Mock private PersistedComplexityReportRepository complexityReports;
    @Mock private PersistedFileMetricRepository fileMetrics;
    @Mock private ReviewFileRepository reviewFiles;
    @Mock private ApplicationEventPublisher events;

    @Test
    void deletesOwnedNonProcessingReviewAndPublishesCleanupAfterward() {
        ReviewManagementService service = service();
        UUID reviewId = UUID.randomUUID();
        AuthenticatedUser principal = principal();
        Review review = ownedReview(principal.userId());
        when(review.getStatus()).thenReturn(Review.Status.FAILED);
        when(reviews.findByIdForUpdate(reviewId)).thenReturn(Optional.of(review));

        service.delete(reviewId, principal);

        InOrder order = inOrder(issues, executions, documentation, complexityReports, fileMetrics,
                reviewFiles, reviews, events);
        order.verify(issues).deleteAllForReview(reviewId);
        order.verify(executions).deleteAllForReview(reviewId);
        order.verify(documentation).deleteAllForReview(reviewId);
        order.verify(complexityReports).deleteAllForReview(reviewId);
        order.verify(fileMetrics).deleteAllForReview(reviewId);
        order.verify(reviewFiles).deleteAllForReview(reviewId);
        order.verify(reviews).delete(review);
        order.verify(events).publishEvent(org.mockito.ArgumentMatchers.any(ReviewDeletedEvent.class));
    }

    @Test
    void rejectsDeletingAReviewBeingProcessed() {
        ReviewManagementService service = service();
        UUID reviewId = UUID.randomUUID();
        AuthenticatedUser principal = principal();
        Review review = ownedReview(principal.userId());
        when(review.getStatus()).thenReturn(Review.Status.PROCESSING);
        when(reviews.findByIdForUpdate(reviewId)).thenReturn(Optional.of(review));

        assertThrows(ReviewStateConflictException.class, () -> service.delete(reviewId, principal));
        verify(reviews, never()).delete(org.mockito.ArgumentMatchers.any(Review.class));
        verify(events, never()).publishEvent(org.mockito.ArgumentMatchers.any(ReviewDeletedEvent.class));
    }

    @Test
    void hidesReviewsOwnedByAnotherUser() {
        ReviewManagementService service = service();
        UUID reviewId = UUID.randomUUID();
        AuthenticatedUser principal = principal();
        Review review = ownedReview(UUID.randomUUID());
        when(reviews.findByIdForUpdate(reviewId)).thenReturn(Optional.of(review));

        assertThrows(ReviewNotFoundException.class, () -> service.delete(reviewId, principal));
        verify(reviews, never()).delete(org.mockito.ArgumentMatchers.any(Review.class));
    }

    private ReviewManagementService service() {
        return new ReviewManagementService(reviews, issues, executions, documentation,
                complexityReports, fileMetrics, reviewFiles, events);
    }

    private AuthenticatedUser principal() {
        return new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), "USER", Instant.now());
    }

    private Review ownedReview(UUID ownerId) {
        Review review = org.mockito.Mockito.mock(Review.class);
        User owner = org.mockito.Mockito.mock(User.class);
        when(review.getUser()).thenReturn(owner);
        when(owner.getId()).thenReturn(ownerId);
        return review;
    }
}




