package com.kshitij.aicodereview.ai.review.controller;

import com.kshitij.aicodereview.ai.review.dto.AiReviewRequest;
import com.kshitij.aicodereview.ai.review.model.CodeReviewResult;
import com.kshitij.aicodereview.ai.review.service.AiCodeReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/reviews")
@Tag(name = "AI Code Review")
public class AiCodeReviewController {

    private final AiCodeReviewService aiCodeReviewService;

    public AiCodeReviewController(AiCodeReviewService aiCodeReviewService) {
        this.aiCodeReviewService = aiCodeReviewService;
    }

    @PostMapping
    @Operation(
            summary = "Review source files with the configured AI provider",
            description = "Accepts small text-based source files in the supported extension allowlist.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "AI review completed"),
            @ApiResponse(responseCode = "400", description = "Invalid source or request", content = @Content()),
            @ApiResponse(responseCode = "429", description = "AI provider rate limit reached", content = @Content()),
            @ApiResponse(responseCode = "502", description = "AI provider failure or invalid response", content = @Content()),
            @ApiResponse(responseCode = "503", description = "AI provider is not configured", content = @Content()),
            @ApiResponse(responseCode = "504", description = "AI provider timed out", content = @Content())
    })
    public CodeReviewResult review(@Valid @RequestBody AiReviewRequest request) {
        return aiCodeReviewService.review(request);
    }
}
