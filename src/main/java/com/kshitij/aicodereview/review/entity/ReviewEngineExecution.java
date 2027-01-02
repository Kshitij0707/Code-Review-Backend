package com.kshitij.aicodereview.review.entity;

import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "review_engine_executions")
public class ReviewEngineExecution {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false)
    private Review review;

    @Column(nullable = false, length = 50)
    private String engine;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AnalysisEngineResult.Status status;

    @Column(columnDefinition = "text")
    private String message;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    protected ReviewEngineExecution() {
    }

    public ReviewEngineExecution(Review review, String engine, AnalysisEngineResult.Status status, String message) {
        this.id = UUID.randomUUID();
        this.review = review;
        this.engine = engine;
        this.status = status;
        this.message = message;
    }

    @PrePersist
    void onCreate() {
        startedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Review getReview() { return review; }
    public String getEngine() { return engine; }
    public AnalysisEngineResult.Status getStatus() { return status; }
    public String getMessage() { return message; }
    public Instant getStartedAt() { return startedAt; }
}
