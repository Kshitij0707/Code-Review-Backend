package com.kshitij.aicodereview.review.service;

import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import com.kshitij.aicodereview.fileprocessing.service.ReviewSourceStager;
import com.kshitij.aicodereview.submission.event.ReviewSubmittedEvent;
import java.util.UUID;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ReviewProcessingDispatcher {

    private static final Logger logger = LoggerFactory.getLogger(ReviewProcessingDispatcher.class);

    private final ThreadPoolTaskExecutor executor;
    private final ReviewProcessingService processingService;
    private final ReviewLifecycleService lifecycle;
    private final ReviewRepository reviews;
    private final ReviewSourceStager sourceStager;

    public ReviewProcessingDispatcher(
            @Qualifier("reviewTaskExecutor") ThreadPoolTaskExecutor executor,
            ReviewProcessingService processingService,
            ReviewLifecycleService lifecycle,
            ReviewRepository reviews,
            ReviewSourceStager sourceStager) {
        this.executor = executor;
        this.processingService = processingService;
        this.lifecycle = lifecycle;
        this.reviews = reviews;
        this.sourceStager = sourceStager;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void dispatchAfterCommit(ReviewSubmittedEvent event) {
        dispatch(event.reviewId());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverPendingReviews() {
        reviews.findAllByStatus(Review.Status.PROCESSING).stream()
                .map(Review::getId)
                .forEach(lifecycle::requeueAfterRestart);
        reviews.findAllByStatus(Review.Status.PENDING).stream()
                .map(Review::getId)
                .forEach(this::dispatch);
    }

    private void dispatch(UUID reviewId) {
        try {
            executor.execute(() -> processingService.process(reviewId));
        } catch (java.util.concurrent.RejectedExecutionException exception) {
            logger.warn("Review queue rejected review {}", reviewId);
            reviews.findById(reviewId).map(Review::getSourceStagingPath)
                    .filter(java.util.Objects::nonNull).map(Path::of).ifPresent(sourceStager::delete);
            lifecycle.fail(reviewId, "Review processing queue is full; submit the review again later");
        }
    }
}




