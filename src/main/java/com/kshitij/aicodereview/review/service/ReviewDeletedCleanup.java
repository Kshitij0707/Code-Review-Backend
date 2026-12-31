package com.kshitij.aicodereview.review.service;

import com.kshitij.aicodereview.fileprocessing.service.ReviewSourceStager;
import com.kshitij.aicodereview.review.event.ReviewDeletedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ReviewDeletedCleanup {

    private final ReviewSourceStager sourceStager;

    public ReviewDeletedCleanup(ReviewSourceStager sourceStager) {
        this.sourceStager = sourceStager;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void cleanup(ReviewDeletedEvent event) {
        sourceStager.delete(event.stagingDirectory());
    }
}

