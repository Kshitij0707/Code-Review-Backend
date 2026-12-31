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
@Table(name = "review_files")
public class ReviewFile {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false)
    private Review review;

    @Column(name = "relative_path", nullable = false, length = 1000)
    private String relativePath;

    @Column(nullable = false, length = 255)
    private String filename;

    @Column(nullable = false, length = 50)
    private String language;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "lines_of_code", nullable = false)
    private int linesOfCode;

    protected ReviewFile() {
    }

    public ReviewFile(Review review, String relativePath, String filename,
                      String language, long fileSize, int linesOfCode) {
        this.id = UUID.randomUUID();
        this.review = review;
        this.relativePath = relativePath;
        this.filename = filename;
        this.language = language;
        this.fileSize = fileSize;
        this.linesOfCode = linesOfCode;
    }

    public UUID getId() { return id; }
    public Review getReview() { return review; }
    public String getRelativePath() { return relativePath; }
    public String getFilename() { return filename; }
    public String getLanguage() { return language; }
    public long getFileSize() { return fileSize; }
    public int getLinesOfCode() { return linesOfCode; }
}

