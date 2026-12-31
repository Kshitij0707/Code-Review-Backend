package com.kshitij.aicodereview.review.controller;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.review.dto.ReviewDetailsResponse;
import com.kshitij.aicodereview.review.dto.ReviewHistoryResponse;
import com.kshitij.aicodereview.review.dto.ReviewStatusResponse;
import com.kshitij.aicodereview.review.dto.ReviewSummaryResponse;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.service.ReviewQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reviews")
@Tag(name = "Review Results")
@SecurityRequirement(name = "bearerAuth")
public class ReviewQueryController {

    private final ReviewQueryService reviewQueryService;

    public ReviewQueryController(ReviewQueryService reviewQueryService) {
        this.reviewQueryService = reviewQueryService;
    }

    @GetMapping
    @Operation(summary = "Search the authenticated user's review history")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paginated review history"),
            @ApiResponse(responseCode = "400", description = "Invalid filter or pagination parameter")
    })
    public ReviewHistoryResponse history(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Parameter(description = "Case-insensitive title substring")
            @RequestParam(required = false) String title,
            @Parameter(description = "Review lifecycle status")
            @RequestParam(required = false) Review.Status status,
            @Parameter(description = "Inclusive lower creation timestamp (ISO-8601)")
            @RequestParam(required = false) Instant createdAfter,
            @Parameter(description = "Inclusive upper creation timestamp (ISO-8601)")
            @RequestParam(required = false) Instant createdBefore,
            @Parameter(description = "Zero-based page index")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size; values above 100 are capped")
            @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Sort field: createdAt, title, or status")
            @RequestParam(defaultValue = "createdAt") String sort,
            @Parameter(description = "Sort direction: ASC or DESC")
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        if (page < 0 || size < 1 || createdAfter != null && createdBefore != null
                && createdAfter.isAfter(createdBefore)) {
            throw new IllegalArgumentException("Invalid review history filters or pagination");
        }
        if (!java.util.Set.of("createdAt", "title", "status").contains(sort)) {
            throw new IllegalArgumentException("Unsupported review history sort field");
        }
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(direction, sort));
        Page<ReviewSummaryResponse> results = reviewQueryService.history(
                principal, title, status, createdAfter, createdBefore, pageable);
        return new ReviewHistoryResponse(results.getContent(), results.getNumber(), results.getSize(),
                results.getTotalElements(), results.getTotalPages(), results.isFirst(), results.isLast());
    }

    @GetMapping("/{reviewId}/status")
    @Operation(summary = "Get the status of an owned review")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Review status"),
            @ApiResponse(responseCode = "404", description = "Review was not found", content = @io.swagger.v3.oas.annotations.media.Content())
    })
    public ReviewStatusResponse status(
            @PathVariable UUID reviewId,
            @AuthenticationPrincipal AuthenticatedUser principal) {
        return reviewQueryService.status(reviewId, principal);
    }

    @GetMapping("/{reviewId}")
    @Operation(summary = "Get results for an owned review")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Review details and available results"),
            @ApiResponse(responseCode = "404", description = "Review was not found", content = @io.swagger.v3.oas.annotations.media.Content())
    })
    public ReviewDetailsResponse details(
            @PathVariable UUID reviewId,
            @AuthenticationPrincipal AuthenticatedUser principal) {
        return reviewQueryService.details(reviewId, principal);
    }
}

