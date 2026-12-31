package com.kshitij.aicodereview.documentation.entity;

import com.kshitij.aicodereview.documentation.model.DocumentationScope;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.entity.ReviewFile;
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
@Table(name = "generated_documentation")
public class GeneratedDocumentation {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false)
    private Review review;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "review_file_id")
    private ReviewFile reviewFile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DocumentationScope scope;

    @Column(length = 1000)
    private String symbol;

    @Column(nullable = false, length = 20)
    private String format;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected GeneratedDocumentation() {
    }

    public GeneratedDocumentation(
            Review review, ReviewFile reviewFile, DocumentationScope scope,
            String symbol, String format, String content) {
        this.id = UUID.randomUUID();
        this.review = review;
        this.reviewFile = reviewFile;
        this.scope = scope;
        this.symbol = symbol;
        this.format = format;
        this.content = content;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Review getReview() { return review; }
    public ReviewFile getReviewFile() { return reviewFile; }
    public DocumentationScope getScope() { return scope; }
    public String getSymbol() { return symbol; }
    public String getFormat() { return format; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }
}


