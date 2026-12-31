package com.kshitij.aicodereview.review.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "review_issues")
public class ReviewIssue {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false)
    private Review review;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "review_file_id")
    private ReviewFile reviewFile;

    @Column(name = "relative_path", length = 1000)
    private String relativePath;

    @Column(name = "line_number")
    private Integer lineNumber;

    @Column(nullable = false, length = 20)
    private String severity;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(nullable = false, length = 50)
    private String source;

    @Column(name = "rule_id", length = 255)
    private String ruleId;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(columnDefinition = "text")
    private String suggestion;

    protected ReviewIssue() {
    }

    public ReviewIssue(
            Review review, ReviewFile reviewFile, String relativePath, Integer lineNumber,
            String severity, String category, String source, String ruleId,
            String title, String description, String suggestion) {
        this.id = UUID.randomUUID();
        this.review = review;
        this.reviewFile = reviewFile;
        this.relativePath = relativePath;
        this.lineNumber = lineNumber;
        this.severity = severity;
        this.category = category;
        this.source = source;
        this.ruleId = ruleId;
        this.title = title;
        this.description = description;
        this.suggestion = suggestion;
    }

    public UUID getId() { return id; }
    public Review getReview() { return review; }
    public ReviewFile getReviewFile() { return reviewFile; }
    public String getRelativePath() { return relativePath; }
    public Integer getLineNumber() { return lineNumber; }
    public String getSeverity() { return severity; }
    public String getCategory() { return category; }
    public String getSource() { return source; }
    public String getRuleId() { return ruleId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getSuggestion() { return suggestion; }
}

