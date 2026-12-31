package com.kshitij.aicodereview.review.dto;

import java.util.List;

public record ReviewHistoryResponse(
        List<ReviewSummaryResponse> content,
        int pageNumber,
        int pageSize,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    public ReviewHistoryResponse {
        content = List.copyOf(content);
    }
}

