package com.kshitij.aicodereview.review.service;

import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewLifecycleService {

    private final ReviewRepository reviews;

    public ReviewLifecycleService(ReviewRepository reviews) {
        this.reviews = reviews;
    }

    @Transactional
    public Optional<Review> begin(UUID reviewId) {
        return reviews.findByIdForUpdate(reviewId).filter(review -> review.getStatus() == Review.Status.PENDING)
                .map(review -> {
                    review.markProcessing();
                    return reviews.save(review);
                });
    }

    @Transactional
    public void complete(UUID reviewId, boolean partial, String reason) {
        reviews.findById(reviewId).ifPresent(review -> {
            if (partial) {
                review.markPartial(reason);
            } else {
                review.markCompleted();
            }
        });
    }

    @Transactional
    public void fail(UUID reviewId, String reason) {
        reviews.findById(reviewId).ifPresent(review -> review.markFailed(reason));
    }

    @Transactional
    public void requeueAfterRestart(UUID reviewId) {
        reviews.findByIdForUpdate(reviewId).ifPresent(review -> {
            if (review.getStatus() == Review.Status.PROCESSING) {
                review.requeueAfterRestart();
            }
        });
    }
}
