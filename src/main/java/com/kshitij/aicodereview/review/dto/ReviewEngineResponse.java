package com.kshitij.aicodereview.review.dto;

import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.time.Instant;

public record ReviewEngineResponse(
        String engine,
        AnalysisEngineResult.Status status,
        String message,
        Instant recordedAt) {
}

