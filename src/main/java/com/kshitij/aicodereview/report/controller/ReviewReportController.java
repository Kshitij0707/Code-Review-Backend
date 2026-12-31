package com.kshitij.aicodereview.report.controller;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.report.model.GeneratedReport;
import com.kshitij.aicodereview.report.model.ReportFormat;
import com.kshitij.aicodereview.report.service.ReviewReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reviews")
@Tag(name = "Review Reports")
@SecurityRequirement(name = "bearerAuth")
public class ReviewReportController {

    private final ReviewReportService reportService;

    public ReviewReportController(ReviewReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/{reviewId}/export")
    @Operation(summary = "Download an owned review report")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Report file"),
            @ApiResponse(responseCode = "400", description = "Unsupported report format"),
            @ApiResponse(responseCode = "404", description = "Review not found"),
            @ApiResponse(responseCode = "409", description = "Review processing has not finished")
    })
    public ResponseEntity<byte[]> export(
            @PathVariable UUID reviewId,
            @Parameter(description = "Supported formats: pdf, html, markdown")
            @RequestParam String format,
            @AuthenticationPrincipal AuthenticatedUser principal) {
        GeneratedReport report = reportService.export(reviewId, principal, ReportFormat.parse(format));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(report.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(report.filename()).build().toString())
                .body(report.content());
    }
}



