package com.kshitij.aicodereview.fileprocessing.service;

import com.kshitij.aicodereview.submission.event.ReviewSourceStagedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ReviewSourceRollbackCleanup {

    private final ReviewSourceStager sourceStager;

    public ReviewSourceRollbackCleanup(ReviewSourceStager sourceStager) {
        this.sourceStager = sourceStager;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void cleanAfterRollback(ReviewSourceStagedEvent event) {
        sourceStager.delete(event.directory());
    }
}

