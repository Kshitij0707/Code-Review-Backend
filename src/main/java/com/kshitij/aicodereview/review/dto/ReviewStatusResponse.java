package com.kshitij.aicodereview.review.dto;

import com.kshitij.aicodereview.review.entity.Review;
import java.time.Instant;
import java.util.UUID;

public record ReviewStatusResponse(
        UUID id,
        String title,
        Review.Status status,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        String failureReason) {
}

