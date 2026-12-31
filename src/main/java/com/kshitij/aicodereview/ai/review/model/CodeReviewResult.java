package com.kshitij.aicodereview.ai.review.model;

import java.util.List;

public record CodeReviewResult(List<AiReviewFinding> findings) {

    public CodeReviewResult {
        findings = List.copyOf(findings);
    }
}
