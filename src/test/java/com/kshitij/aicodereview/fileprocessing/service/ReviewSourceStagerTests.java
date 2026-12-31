package com.kshitij.aicodereview.fileprocessing.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.review.entity.ReviewFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewSourceStagerTests {

    @TempDir
    Path tempDirectory;

    @Test
    void storesAndReloadsOnlyTextSourceAndRemovesStageAfterProcessing() {
        ReviewSourceStager stager = new ReviewSourceStager(tempDirectory.toString());
        UUID reviewId = UUID.randomUUID();
        SourceFile source = new SourceFile("src/Main.java", "Main.java", "JAVA",
                "class Main {}", 13, 1);
        Path directory = stager.store(reviewId, List.of(source));
        ReviewFile reviewFile = new ReviewFile(null, source.relativePath(), source.originalFilename(),
                source.language(), source.fileSize(), source.lineCount());

        List<SourceFile> reloaded = stager.load(directory, List.of(reviewFile));

        assertEquals(source, reloaded.getFirst());
        stager.delete(directory);
        assertFalse(Files.exists(directory));
    }

    @Test
    void rejectsPathsThatCouldEscapeTheReviewDirectory() {
        ReviewSourceStager stager = new ReviewSourceStager(tempDirectory.toString());

        assertThrows(IllegalArgumentException.class, () -> stager.store(UUID.randomUUID(), List.of(
                new SourceFile("../escape.java", "escape.java", "JAVA", "class Escape {}", 15, 1))));
        assertThrows(IllegalArgumentException.class, () -> stager.store(UUID.randomUUID(), List.of(
                new SourceFile("C:/escape.java", "escape.java", "JAVA", "class Escape {}", 15, 1))));
    }

    @Test
    void rejectsDuplicatePathsInsteadOfOverwritingAStagedFile() {
        ReviewSourceStager stager = new ReviewSourceStager(tempDirectory.toString());
        SourceFile source = new SourceFile("Main.java", "Main.java", "JAVA", "class Main {}", 13, 1);

        assertThrows(IllegalArgumentException.class,
                () -> stager.store(UUID.randomUUID(), List.of(source, source)));
    }
}

