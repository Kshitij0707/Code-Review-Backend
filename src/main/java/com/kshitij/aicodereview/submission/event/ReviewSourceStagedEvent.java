package com.kshitij.aicodereview.submission.event;

import java.nio.file.Path;
import java.util.UUID;

public record ReviewSourceStagedEvent(UUID reviewId, Path directory) {
}

