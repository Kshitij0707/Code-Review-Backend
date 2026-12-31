package com.kshitij.aicodereview.report.service;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.report.model.GeneratedReport;
import com.kshitij.aicodereview.report.model.ReportFormat;
import com.kshitij.aicodereview.review.dto.ReviewDetailsResponse;
import com.kshitij.aicodereview.review.dto.ReviewDocumentationResponse;
import com.kshitij.aicodereview.review.dto.ReviewEngineResponse;
import com.kshitij.aicodereview.review.dto.ReviewFileResponse;
import com.kshitij.aicodereview.review.dto.ReviewIssueResponse;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.service.ReviewQueryService;
import com.kshitij.aicodereview.review.service.ReviewStateConflictException;
import com.kshitij.aicodereview.report.pdf.PdfReportRenderer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
public class ReviewReportService {

    private final ReviewQueryService reviewQueryService;

    public ReviewReportService(ReviewQueryService reviewQueryService) {
        this.reviewQueryService = reviewQueryService;
    }

    public GeneratedReport export(UUID reviewId, AuthenticatedUser principal, ReportFormat format) {
        ReviewDetailsResponse review = reviewQueryService.details(reviewId, principal);
        if (review.status() == Review.Status.PENDING || review.status() == Review.Status.PROCESSING) {
            throw new ReviewStateConflictException("A report is available after review processing finishes");
        }
        String markdown = markdown(review);
        byte[] content = switch (format) {
            case MARKDOWN -> markdown.getBytes(StandardCharsets.UTF_8);
            case HTML -> html(markdown).getBytes(StandardCharsets.UTF_8);
            case PDF -> pdf(review);
        };
        return new GeneratedReport(content, contentType(format), "review-" + reviewId + "." + format.extension());
    }

    private String markdown(ReviewDetailsResponse review) {
        StringBuilder text = new StringBuilder();
        text.append("# Code Review: ").append(review.title()).append("\n\n")
                .append("- **Review ID:** ").append(review.id()).append("\n")
                .append("- **Status:** ").append(review.status()).append("\n")
                .append("- **Created:** ").append(review.createdAt()).append("\n");
        if (review.completedAt() != null) {
            text.append("- **Completed:** ").append(review.completedAt()).append("\n");
        }
        if (review.failureReason() != null && !review.failureReason().isBlank()) {
            text.append("- **Processing note:** ").append(review.failureReason()).append("\n");
        }
        if (review.sourceRepositoryUrl() != null) {
            text.append("- **Repository:** ").append(review.sourceRepositoryUrl()).append("\n");
            if (review.sourceRepositoryDefaultBranch() != null) {
                text.append("- **Default branch:** ").append(review.sourceRepositoryDefaultBranch()).append("\n");
            }
        }

        text.append("\n## Complexity metrics\n\n");
        ReviewDetailsResponse.ComplexityMetrics metrics = review.complexity();
        if (metrics == null) {
            text.append("No complexity report is available.\n");
        } else {
            text.append("- Files: ").append(metrics.totalFiles()).append("\n")
                    .append("- Lines of code: ").append(metrics.totalLinesOfCode()).append("\n")
                    .append("- Classes: ").append(value(metrics.totalClasses())).append("\n")
                    .append("- Methods: ").append(value(metrics.totalMethods())).append("\n")
                    .append("- Average method length: ").append(value(metrics.averageMethodLength())).append("\n")
                    .append("- Cyclomatic complexity: ").append(value(metrics.cyclomaticComplexity())).append("\n")
                    .append("- Maintainability index: ").append(value(metrics.maintainabilityIndex())).append("\n");
        }

        text.append("\n## Files\n");
        for (ReviewFileResponse file : review.files()) {
            text.append("\n### ").append(file.relativePath()).append("\n")
                    .append("- Language: ").append(file.language()).append("\n")
                    .append("- Size: ").append(file.fileSize()).append(" bytes\n")
                    .append("- Lines of code: ").append(file.linesOfCode()).append("\n")
                    .append("- Classes: ").append(value(file.classCount())).append("\n")
                    .append("- Methods: ").append(value(file.methodCount())).append("\n")
                    .append("- Cyclomatic complexity: ").append(value(file.cyclomaticComplexity())).append("\n");
        }

        text.append("\n## Findings (").append(review.issues().size()).append(")\n");
        for (ReviewIssueResponse issue : review.issues()) {
            text.append("\n### [").append(issue.severity()).append("] ").append(issue.title()).append("\n")
                    .append("- Source: ").append(issue.source()).append("\n")
                    .append("- Category: ").append(issue.category()).append("\n");
            if (issue.file() != null) {
                text.append("- File: ").append(issue.file()).append("\n");
            }
            if (issue.lineNumber() != null) {
                text.append("- Line: ").append(issue.lineNumber()).append("\n");
            }
            text.append("\n").append(issue.description()).append("\n");
            if (issue.suggestion() != null && !issue.suggestion().isBlank()) {
                text.append("\nSuggestion: ").append(issue.suggestion()).append("\n");
            }
        }

        text.append("\n## Engine results\n");
        for (ReviewEngineResponse engine : review.engines()) {
            text.append("\n- **").append(engine.engine()).append("**: ").append(engine.status());
            if (engine.message() != null && !engine.message().isBlank()) {
                text.append(" — ").append(engine.message());
            }
            text.append("\n");
        }

        text.append("\n## Generated documentation\n");
        for (ReviewDocumentationResponse document : review.documentation()) {
            text.append("\n### ").append(document.scope());
            if (document.file() != null) {
                text.append(" — ").append(document.file());
            }
            if (document.symbol() != null) {
                text.append(" — ").append(document.symbol());
            }
            text.append("\n\n").append(document.content()).append("\n");
        }
        return text.toString();
    }

    private String html(String markdown) {
        return "<!doctype html><html lang=\"en\"><head><meta charset=\"UTF-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>Code review report</title><style>body{font:15px system-ui;max-width:1000px;"
                + "margin:2rem auto;padding:0 1rem}pre{white-space:pre-wrap;overflow-wrap:anywhere}"
                + "</style></head><body><pre>" + HtmlUtils.htmlEscape(markdown)
                + "</pre></body></html>";
    }

    private byte[] pdf(ReviewDetailsResponse review) {
        return new PdfReportRenderer().render(review);
    }

    private String contentType(ReportFormat format) {
        return format == ReportFormat.HTML ? "text/html;charset=UTF-8"
                : format == ReportFormat.MARKDOWN ? "text/markdown;charset=UTF-8" : format.contentType();
    }

    private String value(Object value) {
        return value == null ? "Unavailable" : value.toString();
    }
}
