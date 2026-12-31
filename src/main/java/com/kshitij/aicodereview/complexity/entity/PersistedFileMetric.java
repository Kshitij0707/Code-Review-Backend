package com.kshitij.aicodereview.complexity.entity;

import com.kshitij.aicodereview.review.entity.ReviewFile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "file_metrics")
public class PersistedFileMetric {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_file_id", nullable = false, unique = true)
    private ReviewFile reviewFile;

    @Column(name = "lines_of_code", nullable = false)
    private int linesOfCode;

    @Column(name = "class_count")
    private Integer classCount;

    @Column(name = "method_count")
    private Integer methodCount;

    @Column(name = "average_method_length")
    private Double averageMethodLength;

    @Column(name = "cyclomatic_complexity")
    private Integer cyclomaticComplexity;

    @Column(name = "maintainability_index")
    private Double maintainabilityIndex;

    protected PersistedFileMetric() {
    }

    public PersistedFileMetric(
            ReviewFile reviewFile, int linesOfCode, Integer classCount, Integer methodCount,
            Double averageMethodLength, Integer cyclomaticComplexity, Double maintainabilityIndex) {
        this.id = UUID.randomUUID();
        this.reviewFile = reviewFile;
        this.linesOfCode = linesOfCode;
        this.classCount = classCount;
        this.methodCount = methodCount;
        this.averageMethodLength = averageMethodLength;
        this.cyclomaticComplexity = cyclomaticComplexity;
        this.maintainabilityIndex = maintainabilityIndex;
    }

    public UUID getId() { return id; }
    public ReviewFile getReviewFile() { return reviewFile; }
    public int getLinesOfCode() { return linesOfCode; }
    public Integer getClassCount() { return classCount; }
    public Integer getMethodCount() { return methodCount; }
    public Double getAverageMethodLength() { return averageMethodLength; }
    public Integer getCyclomaticComplexity() { return cyclomaticComplexity; }
    public Double getMaintainabilityIndex() { return maintainabilityIndex; }
}

