package com.kshitij.aicodereview.submission.controller;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.submission.dto.CreateReviewResponse;
import com.kshitij.aicodereview.submission.dto.GitHubRepositoryRequest;
import com.kshitij.aicodereview.submission.dto.PastedCodeRequest;
import com.kshitij.aicodereview.submission.service.GitHubSubmissionService;
import com.kshitij.aicodereview.submission.service.SubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/reviews")
@Tag(name = "Review Submissions")
public class SubmissionController {

    private final SubmissionService submissionService;
    private final GitHubSubmissionService gitHubSubmissionService;

    public SubmissionController(
            SubmissionService submissionService, GitHubSubmissionService gitHubSubmissionService) {
        this.submissionService = submissionService;
        this.gitHubSubmissionService = gitHubSubmissionService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Submit one or more source files",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Review created"),
            @ApiResponse(responseCode = "400", description = "Invalid, unsupported, or oversized source file", content = @Content()),
            @ApiResponse(responseCode = "413", description = "Multipart request or file is too large", content = @Content())
    })
    public CreateReviewResponse submitFiles(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Parameter(description = "Optional review title")
            @RequestParam(required = false) String title,
            @Parameter(description = "One or more source files")
            @RequestPart("files") List<MultipartFile> files) {
        return submissionService.submitFiles(principal, title, files);
    }

    @PostMapping(value = "/zip", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Submit a ZIP project archive",
            description = "Processes a ZIP archive with configured entry and size limits; nested archives and unsupported files are not analyzed.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Review created"),
            @ApiResponse(responseCode = "400", description = "Invalid archive or no supported source files", content = @Content()),
            @ApiResponse(responseCode = "413", description = "Archive exceeds the upload limit", content = @Content())
    })
    public CreateReviewResponse submitZip(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Parameter(description = "Optional review title")
            @RequestParam(required = false) String title,
            @Parameter(description = "ZIP archive (maximum configured size: 25 MB)")
            @RequestPart("file") MultipartFile file) {
        return submissionService.submitZip(principal, title, file);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Submit pasted source code",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Review created"),
            @ApiResponse(responseCode = "400", description = "Invalid or unsupported pasted source", content = @Content())
    })
    public CreateReviewResponse submitPastedCode(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody PastedCodeRequest request) {
        return submissionService.submitPastedCode(principal, request);
    }

    @PostMapping(value = "/github", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Submit a public GitHub repository for review",
            description = "Only public canonical github.com repository URLs are accepted; private repository authentication is not supported.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Review created from the public repository"),
            @ApiResponse(responseCode = "400", description = "Invalid repository URL or no supported source files", content = @Content()),
            @ApiResponse(responseCode = "404", description = "Repository is private, missing, or inaccessible", content = @Content()),
            @ApiResponse(responseCode = "413", description = "Repository archive exceeds the download limit", content = @Content()),
            @ApiResponse(responseCode = "429", description = "GitHub rate limit reached", content = @Content()),
            @ApiResponse(responseCode = "502", description = "GitHub network or archive failure", content = @Content()),
            @ApiResponse(responseCode = "504", description = "GitHub request timed out", content = @Content())
    })
    public CreateReviewResponse submitGitHubRepository(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody GitHubRepositoryRequest request) {
        return gitHubSubmissionService.submit(principal, request);
    }
}

