package com.kshitij.aicodereview.report.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.documentation.model.DocumentationScope;
import com.kshitij.aicodereview.report.pdf.PdfReportRenderer;
import com.kshitij.aicodereview.report.model.ReportFormat;
import com.kshitij.aicodereview.review.dto.ReviewDetailsResponse;
import com.kshitij.aicodereview.review.dto.ReviewDocumentationResponse;
import com.kshitij.aicodereview.review.dto.ReviewEngineResponse;
import com.kshitij.aicodereview.review.dto.ReviewFileResponse;
import com.kshitij.aicodereview.review.dto.ReviewIssueResponse;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.service.ReviewQueryService;
import com.kshitij.aicodereview.review.service.ReviewStateConflictException;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewReportServiceTests {

    @Mock
    private ReviewQueryService reviewQueryService;

    @Test
    void createsMarkdownHtmlAndPdfWithExpectedDownloadMetadata() {
        ReviewReportService service = new ReviewReportService(reviewQueryService);
        UUID reviewId = UUID.randomUUID();
        AuthenticatedUser principal = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), "USER", Instant.now());
        when(reviewQueryService.details(reviewId, principal)).thenReturn(review(reviewId, Review.Status.COMPLETED));

        var markdown = service.export(reviewId, principal, ReportFormat.MARKDOWN);
        var html = service.export(reviewId, principal, ReportFormat.HTML);
        var pdf = service.export(reviewId, principal, ReportFormat.PDF);

        String markdownText = new String(markdown.content(), StandardCharsets.UTF_8);
        assertTrue(markdownText.contains("Review <unsafe>"));
        assertTrue(markdownText.contains("- Lines of code: 29"));
        assertTrue(markdownText.contains("### src/Main.java\n- Language: JAVA\n- Size: 4096 bytes\n- Lines of code: 29"));
        assertEquals("review-" + reviewId + ".markdown", markdown.filename());
        assertTrue(new String(html.content(), StandardCharsets.UTF_8).contains("&lt;unsafe&gt;"));
        assertFalse(new String(html.content(), StandardCharsets.UTF_8).contains("<unsafe>"));
        assertArrayEquals("%PDF-".getBytes(StandardCharsets.US_ASCII),
                java.util.Arrays.copyOf(pdf.content(), 5));
        assertEquals("application/pdf", pdf.contentType());
        try (PDDocument document = Loader.loadPDF(pdf.content())) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("Executive Summary"));
            assertTrue(text.contains("Static Analysis Results"));
            assertTrue(text.contains("Code Review Findings"));
            assertTrue(text.contains("Complexity Metrics"));
            assertTrue(text.contains("Generated Documentation"));
            assertTrue(text.contains("LINES OF CODE"));
            assertTrue(text.contains("29"));
        } catch (java.io.IOException exception) {
            throw new AssertionError(exception);
        }

        verify(reviewQueryService, org.mockito.Mockito.times(3)).details(reviewId, principal);
    }

    @Test
    void refusesToExportBeforeProcessingFinishes() {
        ReviewReportService service = new ReviewReportService(reviewQueryService);
        UUID reviewId = UUID.randomUUID();
        AuthenticatedUser principal = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), "USER", Instant.now());
        when(reviewQueryService.details(reviewId, principal)).thenReturn(review(reviewId, Review.Status.PROCESSING));

        assertThrows(ReviewStateConflictException.class,
                () -> service.export(reviewId, principal, ReportFormat.PDF));
    }

    @Test
    void paginatesLongFindingDescriptionsAndSuggestionsWithoutDroppingText() {
        UUID reviewId = UUID.randomUUID();
        String description = "DESCRIPTION_START "
                + String.join(" ", java.util.Collections.nCopies(600, "description-token"))
                + " DESCRIPTION_END";
        String suggestion = "SUGGESTION_START "
                + String.join(" ", java.util.Collections.nCopies(600, "suggestion-token"))
                + " SUGGESTION_END";
        ReviewIssueResponse issue = new ReviewIssueResponse("src/Main.java", 42, "HIGH", "BUG", "PMD",
                "LongFinding", "TITLE_START " + "unbroken-title-token".repeat(180) + " TITLE_END",
                description, suggestion);
        byte[] pdf = new PdfReportRenderer().render(review(reviewId, Review.Status.COMPLETED, List.of(issue)));

        try (PDDocument document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(document.getNumberOfPages() > 5);
            assertTrue(text.contains("Continued"));
            assertTrue(text.contains("TITLE_START"));
            assertTrue(text.contains("TITLE_END"));
            assertTrue(text.contains("DESCRIPTION_START"));
            assertTrue(text.contains("DESCRIPTION_END"));
            assertTrue(text.contains("SUGGESTION_START"));
            assertTrue(text.contains("SUGGESTION_END"));
        } catch (java.io.IOException exception) {
            throw new AssertionError(exception);
        }
    }

    @Test
    void rejectsUnknownReportFormat() {
        assertThrows(IllegalArgumentException.class, () -> ReportFormat.parse("docx"));
    }

    private ReviewDetailsResponse review(UUID id, Review.Status status) {
        return review(id, status, List.of(
                new ReviewIssueResponse("src/Main.java", 42, "HIGH", "BUG", "PMD", "AvoidX",
                        "Potential null dereference", "The method may dereference a value without a null check.",
                        "Add an explicit null guard.")));
    }

    private ReviewDetailsResponse review(UUID id, Review.Status status, List<ReviewIssueResponse> issues) {
        ReviewDetailsResponse.ComplexityMetrics complexity =
                new ReviewDetailsResponse.ComplexityMetrics(1, 29, 2, 8, 14.0, 12, 82.0);
        List<ReviewFileResponse> files = List.of(
                new ReviewFileResponse("src/Main.java", "Main.java", "JAVA", 4096, 29, 2, 8, 14.0, 12, 82.0));
        List<ReviewEngineResponse> engines = List.of(
                new ReviewEngineResponse("CHECKSTYLE", AnalysisEngineResult.Status.SUCCEEDED, null, Instant.now()),
                new ReviewEngineResponse("PMD", AnalysisEngineResult.Status.FAILED, "One or more PMD violations were found.", Instant.now()),
                new ReviewEngineResponse("SPOTBUGS", AnalysisEngineResult.Status.SKIPPED, "No Java bytecode was available.", Instant.now()),
                new ReviewEngineResponse("DOCUMENTATION", AnalysisEngineResult.Status.SUCCEEDED, null, Instant.now()));
        List<ReviewDocumentationResponse> documentation = List.of(
                new ReviewDocumentationResponse(null, DocumentationScope.PROJECT, null, "MARKDOWN", "Project overview.\n\n/** Main documentation. */", Instant.now()),
                new ReviewDocumentationResponse("src/Main.java", DocumentationScope.TYPE, "sample.Main", "JAVADOC", "/** Main application type. */", Instant.now()),
                new ReviewDocumentationResponse("src/Main.java", DocumentationScope.CALLABLE, "sample.Main#void run()", "JAVADOC",
                        "/** Runs the application.\n * @param input source input\n * @return execution status\n */", Instant.now()));
        return new ReviewDetailsResponse(id, "Review <unsafe>", status, Instant.now(), null,
                status == Review.Status.COMPLETED ? Instant.now() : null, null,
                null, null, null, "main", complexity, files, issues, engines, documentation);
    }
}
