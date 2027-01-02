package com.kshitij.aicodereview.review.entity;

import com.kshitij.aicodereview.user.entity.User;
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
@Table(name = "reviews")
public class Review {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "failure_reason", columnDefinition = "text")
    private String failureReason;

    @Column(name = "source_repository_url", length = 500)
    private String sourceRepositoryUrl;

    @Column(name = "source_repository_owner", length = 100)
    private String sourceRepositoryOwner;

    @Column(name = "source_repository_name", length = 100)
    private String sourceRepositoryName;

    @Column(name = "source_repository_default_branch", length = 255)
    private String sourceRepositoryDefaultBranch;

    @Column(name = "source_staging_path", length = 2000)
    private String sourceStagingPath;

    protected Review() {
    }

    public Review(User user, String title) {
        this(user, title, null, null, null, null);
    }

    public Review(
            User user, String title, String repositoryUrl, String repositoryOwner,
            String repositoryName, String repositoryDefaultBranch) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.title = title;
        this.status = Status.PENDING;
        this.sourceRepositoryUrl = repositoryUrl;
        this.sourceRepositoryOwner = repositoryOwner;
        this.sourceRepositoryName = repositoryName;
        this.sourceRepositoryDefaultBranch = repositoryDefaultBranch;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public User getUser() { return user; }
    public String getTitle() { return title; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public String getFailureReason() { return failureReason; }
    public String getSourceRepositoryUrl() { return sourceRepositoryUrl; }
    public String getSourceRepositoryOwner() { return sourceRepositoryOwner; }
    public String getSourceRepositoryName() { return sourceRepositoryName; }
    public String getSourceRepositoryDefaultBranch() { return sourceRepositoryDefaultBranch; }
    public String getSourceStagingPath() { return sourceStagingPath; }

    public void setSourceStagingPath(String sourceStagingPath) {
        this.sourceStagingPath = sourceStagingPath;
    }

    public void setResolvedRepositoryMetadata(String owner, String name, String defaultBranch) {
        sourceRepositoryOwner = owner;
        sourceRepositoryName = name;
        sourceRepositoryDefaultBranch = defaultBranch;
    }

    public void markProcessing() {
        status = Status.PROCESSING;
        startedAt = Instant.now();
    }

    public void requeueAfterRestart() {
        status = Status.PENDING;
        startedAt = null;
    }

    public void markCompleted() {
        status = Status.COMPLETED;
        completedAt = Instant.now();
        sourceStagingPath = null;
    }

    public void markFailed(String reason) {
        status = Status.FAILED;
        failureReason = reason;
        completedAt = Instant.now();
        sourceStagingPath = null;
    }

    public void markPartial(String reason) {
        status = Status.PARTIAL;
        failureReason = reason;
        completedAt = Instant.now();
        sourceStagingPath = null;
    }

    public enum Status {
        PENDING,
        PROCESSING,
        COMPLETED,
        PARTIAL,
        FAILED
    }
}
