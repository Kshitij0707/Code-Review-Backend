package com.kshitij.aicodereview.submission.dto;

import com.kshitij.aicodereview.review.entity.Review;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateReviewResponse(
        UUID id,
        String title,
        Review.Status status,
        Instant createdAt,
        int acceptedFileCount,
        List<SubmittedFileResponse> files) {
}

