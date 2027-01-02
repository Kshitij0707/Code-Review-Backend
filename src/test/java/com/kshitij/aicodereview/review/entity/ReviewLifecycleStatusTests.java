package com.kshitij.aicodereview.review.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import com.kshitij.aicodereview.user.entity.User;
import org.junit.jupiter.api.Test;

class ReviewLifecycleStatusTests {

    @Test
    void markCompletedSetsCompletedStatus() {
        Review review = new Review(new User("User", "user@example.com", "hash"), "Completed review");

        review.markCompleted();

        assertEquals(Review.Status.COMPLETED, review.getStatus());
        assertNotNull(review.getCompletedAt());
        assertNull(review.getFailureReason());
        assertNull(review.getSourceStagingPath());
    }

    @Test
    void markPartialPreservesOptionalFailureReason() {
        Review review = new Review(new User("User", "user@example.com", "hash"), "Partial review");

        review.markPartial("AI review failed; Documentation generation failed");

        assertEquals(Review.Status.PARTIAL, review.getStatus());
        assertNotNull(review.getCompletedAt());
        assertEquals("AI review failed; Documentation generation failed", review.getFailureReason());
    }

    @Test
    void markFailedPreservesCoreFailureReason() {
        Review review = new Review(new User("User", "user@example.com", "hash"), "Failed review");

        review.markFailed("Public GitHub source acquisition failed");

        assertEquals(Review.Status.FAILED, review.getStatus());
        assertNotNull(review.getCompletedAt());
        assertEquals("Public GitHub source acquisition failed", review.getFailureReason());
    }

    @Test
    void engineExecutionAndFailureReasonPreserveLongDiagnosticText() {
        Review review = new Review(new User("User", "user@example.com", "hash"), "Long diagnostics");
        String longMessage = "Detailed compiler diagnostic ".repeat(100);

        ReviewEngineExecution execution = new ReviewEngineExecution(
                review, "SPOTBUGS", AnalysisEngineResult.Status.FAILED, longMessage);
        review.markFailed(longMessage);

        assertEquals(longMessage, execution.getMessage());
        assertEquals(longMessage, review.getFailureReason());
    }
}
