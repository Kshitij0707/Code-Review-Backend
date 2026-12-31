package com.kshitij.aicodereview.review.event;

import java.nio.file.Path;
import java.util.UUID;

public record ReviewDeletedEvent(UUID reviewId, Path stagingDirectory) {
}

