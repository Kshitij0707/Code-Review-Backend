package com.kshitij.aicodereview.complexity.entity;

import com.kshitij.aicodereview.review.entity.Review;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "complexity_reports")
public class PersistedComplexityReport {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false, unique = true)
    private Review review;

    @Column(name = "total_files", nullable = false)
    private int totalFiles;

    @Column(name = "total_lines_of_code", nullable = false)
    private int totalLinesOfCode;

    @Column(name = "total_classes")
    private Integer totalClasses;

    @Column(name = "total_methods")
    private Integer totalMethods;

    @Column(name = "average_method_length")
    private Double averageMethodLength;

    @Column(name = "cyclomatic_complexity")
    private Integer cyclomaticComplexity;

    @Column(name = "maintainability_index")
    private Double maintainabilityIndex;

    protected PersistedComplexityReport() {
    }

    public PersistedComplexityReport(
            Review review, int totalFiles, int totalLinesOfCode, Integer totalClasses,
            Integer totalMethods, Double averageMethodLength, Integer cyclomaticComplexity,
            Double maintainabilityIndex) {
        this.id = UUID.randomUUID();
        this.review = review;
        this.totalFiles = totalFiles;
        this.totalLinesOfCode = totalLinesOfCode;
        this.totalClasses = totalClasses;
        this.totalMethods = totalMethods;
        this.averageMethodLength = averageMethodLength;
        this.cyclomaticComplexity = cyclomaticComplexity;
        this.maintainabilityIndex = maintainabilityIndex;
    }

    public UUID getId() { return id; }
    public Review getReview() { return review; }
    public int getTotalFiles() { return totalFiles; }
    public int getTotalLinesOfCode() { return totalLinesOfCode; }
    public Integer getTotalClasses() { return totalClasses; }
    public Integer getTotalMethods() { return totalMethods; }
    public Double getAverageMethodLength() { return averageMethodLength; }
    public Integer getCyclomaticComplexity() { return cyclomaticComplexity; }
    public Double getMaintainabilityIndex() { return maintainabilityIndex; }
}

