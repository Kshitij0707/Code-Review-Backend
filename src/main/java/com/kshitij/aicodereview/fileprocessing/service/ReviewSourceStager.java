package com.kshitij.aicodereview.fileprocessing.service;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ReviewSourceStager {

    private final Path stagingRoot;

    public ReviewSourceStager(@Value("${app.review.staging-directory:${java.io.tmpdir}/aicodereview}") String stagingRoot) {
        String configuredRoot = stagingRoot == null || stagingRoot.isBlank()
                ? Path.of(System.getProperty("java.io.tmpdir"), "aicodereview").toString()
                : stagingRoot;
        this.stagingRoot = Path.of(configuredRoot).toAbsolutePath().normalize();
    }

    public Path store(UUID reviewId, List<SourceFile> sourceFiles) {
        if (reviewId == null || sourceFiles == null || sourceFiles.isEmpty()) {
            throw new IllegalArgumentException("Review and source files are required for staging");
        }
        Path reviewDirectory = stagingRoot.resolve(reviewId.toString()).normalize();
        if (!reviewDirectory.startsWith(stagingRoot)) {
            throw new IllegalArgumentException("Invalid review staging location");
        }
        try {
            Files.createDirectories(stagingRoot);
            Files.createDirectory(reviewDirectory);
            setPrivatePermissions(reviewDirectory, true);
            Set<String> storedPaths = new HashSet<>();
            for (SourceFile source : sourceFiles) {
                if (source == null || source.relativePath() == null || source.content() == null
                        || source.relativePath().isBlank() || source.relativePath().contains(":")
                        || source.relativePath().contains("..") || !storedPaths.add(source.relativePath())) {
                    throw new IllegalArgumentException("Source paths must be present and unique for staging");
                }
                Path relative = Path.of(source.relativePath());
                Path target = reviewDirectory.resolve(relative).normalize();
                if (!target.startsWith(reviewDirectory)) {
                    throw new IllegalArgumentException("Source path escapes the private staging directory");
                }
                Files.createDirectories(target.getParent());
                setPrivatePermissions(target.getParent(), true);
                Files.writeString(target, source.content(), StandardCharsets.UTF_8);
                setPrivatePermissions(target, false);
            }
            return reviewDirectory;
        } catch (IOException | RuntimeException exception) {
            delete(reviewDirectory);
            if (exception instanceof IllegalArgumentException invalid) {
                throw invalid;
            }
            throw new IllegalStateException("Could not stage review source files", exception);
        }
    }

    public List<SourceFile> load(Path reviewDirectory, List<com.kshitij.aicodereview.review.entity.ReviewFile> files) {
        if (reviewDirectory == null) {
            throw new IllegalArgumentException("Review source staging location is missing");
        }
        Path normalizedDirectory = reviewDirectory.toAbsolutePath().normalize();
        if (!normalizedDirectory.startsWith(stagingRoot) || normalizedDirectory.equals(stagingRoot)) {
            throw new IllegalArgumentException("Review source staging location is outside the configured private directory");
        }
        return files.stream().map(file -> {
            Path sourcePath = normalizedDirectory.resolve(file.getRelativePath()).normalize();
            if (!sourcePath.startsWith(normalizedDirectory) || containsSymbolicLink(normalizedDirectory, sourcePath)
                    || !Files.isRegularFile(sourcePath, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalStateException("Staged review source file is unavailable");
            }
            try {
                String content = Files.readString(sourcePath, StandardCharsets.UTF_8);
                return new SourceFile(file.getRelativePath(), file.getFilename(), file.getLanguage(),
                        content, file.getFileSize(), file.getLinesOfCode());
            } catch (IOException exception) {
                throw new IllegalStateException("Staged review source file could not be read", exception);
            }
        }).toList();
    }

    private boolean containsSymbolicLink(Path directory, Path target) {
        Path current = directory;
        for (Path part : directory.relativize(target)) {
            current = current.resolve(part);
            if (Files.isSymbolicLink(current)) {
                return true;
            }
        }
        return false;
    }

    private void setPrivatePermissions(Path path, boolean directory) throws IOException {
        try {
            Set<PosixFilePermission> permissions = new HashSet<>(Set.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            if (directory) {
                permissions.add(PosixFilePermission.OWNER_EXECUTE);
            }
            Files.setPosixFilePermissions(path, permissions);
        } catch (UnsupportedOperationException ignored) {
            // Windows ACLs inherit from the configured private staging directory.
        }
    }

    public void delete(Path reviewDirectory) {
        if (reviewDirectory == null) {
            return;
        }
        Path normalizedDirectory = reviewDirectory.toAbsolutePath().normalize();
        if (!normalizedDirectory.startsWith(stagingRoot) || normalizedDirectory.equals(stagingRoot)) {
            return;
        }
        try (var paths = Files.walk(normalizedDirectory)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Cleanup is best-effort so it never masks the review result.
                }
            });
        } catch (IOException ignored) {
            // Cleanup is best-effort so it never masks the review result.
        }
    }
}






