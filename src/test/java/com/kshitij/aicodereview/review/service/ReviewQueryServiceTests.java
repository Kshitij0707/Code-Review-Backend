package com.kshitij.aicodereview.review.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.entity.ReviewFile;
import com.kshitij.aicodereview.review.repository.ReviewEngineExecutionRepository;
import com.kshitij.aicodereview.review.repository.ReviewFileRepository;
import com.kshitij.aicodereview.review.repository.ReviewIssueRepository;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import com.kshitij.aicodereview.complexity.repository.PersistedComplexityReportRepository;
import com.kshitij.aicodereview.complexity.repository.PersistedFileMetricRepository;
import com.kshitij.aicodereview.complexity.entity.PersistedComplexityReport;
import com.kshitij.aicodereview.documentation.repository.GeneratedDocumentationRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.List;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewQueryServiceTests {

    @Mock
    private ReviewRepository reviews;
    @Mock
    private ReviewFileRepository reviewFiles;
    @Mock
    private ReviewIssueRepository issues;
    @Mock
    private ReviewEngineExecutionRepository executions;
    @Mock
    private PersistedComplexityReportRepository complexityReports;
    @Mock
    private PersistedFileMetricRepository fileMetrics;
    @Mock
    private GeneratedDocumentationRepository documentation;

    @Test
    void returnsStatusForOwnerUsingAuthenticatedPrincipalId() {
        ReviewQueryService service = service();
        UUID reviewId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        AuthenticatedUser principal = new AuthenticatedUser(userId, UUID.randomUUID(), "USER", Instant.now());
        Review review = org.mockito.Mockito.mock(Review.class);
        when(reviews.findByIdAndUser_Id(reviewId, userId)).thenReturn(Optional.of(review));
        when(review.getId()).thenReturn(reviewId);
        when(review.getTitle()).thenReturn("Service review");
        when(review.getStatus()).thenReturn(Review.Status.PROCESSING);

        var response = service.status(reviewId, principal);

        assertEquals(reviewId, response.id());
        assertEquals(Review.Status.PROCESSING, response.status());
        verify(reviews).findByIdAndUser_Id(reviewId, userId);
    }

    @Test
    void hidesReviewsThatDoNotBelongToAuthenticatedPrincipal() {
        ReviewQueryService service = service();
        UUID reviewId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        AuthenticatedUser principal = new AuthenticatedUser(userId, UUID.randomUUID(), "USER", Instant.now());
        when(reviews.findByIdAndUser_Id(reviewId, userId)).thenReturn(Optional.empty());

        assertThrows(ReviewNotFoundException.class, () -> service.status(reviewId, principal));
    }

    @Test
    void searchesOnlyTheAuthenticatedUsersReviews() {
        ReviewQueryService service = service();
        UUID userId = UUID.randomUUID();
        AuthenticatedUser principal = new AuthenticatedUser(userId, UUID.randomUUID(), "USER", Instant.now());
        Review review = org.mockito.Mockito.mock(Review.class);
        UUID reviewId = UUID.randomUUID();
        when(review.getId()).thenReturn(reviewId);
        when(review.getTitle()).thenReturn("Java review");
        when(review.getStatus()).thenReturn(Review.Status.FAILED);
        when(reviews.searchOwned(userId, "Java", Review.Status.FAILED, null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"))))
                .thenReturn(new PageImpl<>(List.of(review)));

        var result = service.history(principal, " Java ", Review.Status.FAILED, null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertEquals(1, result.getTotalElements());
        assertEquals(reviewId, result.getContent().getFirst().id());
        verify(reviews).searchOwned(userId, "Java", Review.Status.FAILED, null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @Test
    void reviewDetailsLocIsTheSumOfAnalyzedFileLoc() {
        ReviewQueryService service = service();
        UUID reviewId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        AuthenticatedUser principal = new AuthenticatedUser(userId, UUID.randomUUID(), "USER", Instant.now());
        Review review = org.mockito.Mockito.mock(Review.class);
        ReviewFile first = org.mockito.Mockito.mock(ReviewFile.class);
        ReviewFile second = org.mockito.Mockito.mock(ReviewFile.class);

        when(reviews.findByIdAndUser_Id(reviewId, userId)).thenReturn(Optional.of(review));
        when(review.getId()).thenReturn(reviewId);
        when(review.getTitle()).thenReturn("LOC review");
        when(review.getStatus()).thenReturn(Review.Status.COMPLETED);
        when(reviewFiles.findAllByReview_Id(reviewId)).thenReturn(List.of(first, second));
        when(first.getId()).thenReturn(UUID.randomUUID());
        when(first.getRelativePath()).thenReturn("Main.java");
        when(first.getFilename()).thenReturn("Main.java");
        when(first.getLanguage()).thenReturn("JAVA");
        when(first.getFileSize()).thenReturn(100L);
        when(first.getLinesOfCode()).thenReturn(29);
        when(second.getId()).thenReturn(UUID.randomUUID());
        when(second.getRelativePath()).thenReturn("Helper.java");
        when(second.getFilename()).thenReturn("Helper.java");
        when(second.getLanguage()).thenReturn("JAVA");
        when(second.getFileSize()).thenReturn(50L);
        when(second.getLinesOfCode()).thenReturn(4);
        when(fileMetrics.findAllByReviewFile_Review_Id(reviewId)).thenReturn(List.of());
        when(issues.findAllByReview_IdOrderBySeverityAscIdAsc(reviewId)).thenReturn(List.of());
        when(executions.findAllByReview_IdOrderByStartedAtAsc(reviewId)).thenReturn(List.of());
        when(documentation.findAllByReview_IdOrderByCreatedAtAsc(reviewId)).thenReturn(List.of());
        PersistedComplexityReport persisted = new PersistedComplexityReport(
                review, 2, 23, null, null, null, null, null);
        when(complexityReports.findByReview_Id(reviewId)).thenReturn(Optional.of(persisted));

        var details = service.details(reviewId, principal);

        assertEquals(29, details.files().get(0).linesOfCode());
        assertEquals(4, details.files().get(1).linesOfCode());
        assertEquals(33, details.complexity().totalLinesOfCode());
        assertEquals(details.files().stream().mapToInt(com.kshitij.aicodereview.review.dto.ReviewFileResponse::linesOfCode).sum(),
                details.complexity().totalLinesOfCode());
    }

    private ReviewQueryService service() {
        return new ReviewQueryService(reviews, reviewFiles, issues, executions,
                complexityReports, fileMetrics, documentation);
    }
}

