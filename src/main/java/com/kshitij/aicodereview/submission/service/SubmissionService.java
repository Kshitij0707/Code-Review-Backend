package com.kshitij.aicodereview.submission.service;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.common.exception.UserNotFoundException;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.fileprocessing.service.ReviewSourceStager;
import com.kshitij.aicodereview.fileprocessing.service.ZipSourceProcessor;
import com.kshitij.aicodereview.fileprocessing.validation.SourceFileValidator;
import com.kshitij.aicodereview.github.model.GitHubRepositoryAddress;
import com.kshitij.aicodereview.github.model.GitHubRepositorySources;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.entity.ReviewFile;
import com.kshitij.aicodereview.review.repository.ReviewFileRepository;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import com.kshitij.aicodereview.submission.dto.CreateReviewResponse;
import com.kshitij.aicodereview.submission.dto.PastedCodeRequest;
import com.kshitij.aicodereview.submission.dto.SubmittedFileResponse;
import com.kshitij.aicodereview.submission.event.ReviewSubmittedEvent;
import com.kshitij.aicodereview.submission.event.ReviewSourceStagedEvent;
import com.kshitij.aicodereview.user.entity.User;
import com.kshitij.aicodereview.user.repository.UserRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class SubmissionService {

    private final UserRepository users;
    private final ReviewRepository reviews;
    private final ReviewFileRepository reviewFiles;
    private final SourceFileValidator sourceFileValidator;
    private final ZipSourceProcessor zipSourceProcessor;
    private final ReviewSourceStager sourceStager;
    private final ApplicationEventPublisher eventPublisher;
    private final int maximumAcceptedFiles;

    public SubmissionService(
            UserRepository users,
            ReviewRepository reviews,
            ReviewFileRepository reviewFiles,
            SourceFileValidator sourceFileValidator,
            ZipSourceProcessor zipSourceProcessor,
            ReviewSourceStager sourceStager,
            ApplicationEventPublisher eventPublisher,
            @Value("${app.submission.max-accepted-files:500}") int maximumAcceptedFiles) {
        this.users = users;
        this.reviews = reviews;
        this.reviewFiles = reviewFiles;
        this.sourceFileValidator = sourceFileValidator;
        this.zipSourceProcessor = zipSourceProcessor;
        this.sourceStager = sourceStager;
        this.eventPublisher = eventPublisher;
        this.maximumAcceptedFiles = maximumAcceptedFiles;
    }

    @Transactional
    public CreateReviewResponse submitFiles(
            AuthenticatedUser principal, String requestedTitle, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("At least one source file is required");
        }
        validateFileCount(files.size());

        List<SourceFile> accepted = new ArrayList<>(files.size());
        for (MultipartFile file : files) {
            if (file.isEmpty()) {
                throw new IllegalArgumentException("Source files must not be empty");
            }
            String filename = sourceFileValidator.validateFilename(file.getOriginalFilename());
            try {
                String content = sourceFileValidator.validateAndDecode(file.getBytes(), filename);
                accepted.add(createSourceFile(filename, content));
            } catch (IOException exception) {
                throw new IllegalArgumentException("Could not read uploaded source file: " + filename);
            }
        }

        String title = resolveTitle(requestedTitle, accepted);
        return persistSubmission(principal, title, accepted);
    }

    @Transactional
    public CreateReviewResponse submitPastedCode(
            AuthenticatedUser principal, PastedCodeRequest request) {
        String filename = sourceFileValidator.validateFilename(request.filename());
        byte[] bytes = request.code().getBytes(StandardCharsets.UTF_8);
        String content = sourceFileValidator.validateAndDecode(bytes, filename);
        SourceFile source = createSourceFile(filename, content);

        String title = request.title() == null || request.title().isBlank()
                ? "Pasted " + source.originalFilename()
                : request.title().trim();
        return persistSubmission(principal, title, List.of(source));
    }

    @Transactional
    public CreateReviewResponse submitZip(
            AuthenticatedUser principal, String requestedTitle, MultipartFile archive) {
        List<SourceFile> accepted = zipSourceProcessor.process(archive);
        validateFileCount(accepted.size());
        String title = requestedTitle == null || requestedTitle.isBlank()
                ? resolveTitle(null, accepted)
                : requestedTitle.trim();
        return persistSubmission(principal, title, accepted);
    }

    @Transactional
    public CreateReviewResponse submitGitHubRepository(
            AuthenticatedUser principal, String requestedTitle, GitHubRepositoryAddress repository) {
        String title = requestedTitle == null || requestedTitle.isBlank()
                ? repository.owner() + "/" + repository.repository()
                : requestedTitle.trim();
        User user = users.findById(principal.userId()).orElseThrow(UserNotFoundException::new);
        Review review = reviews.saveAndFlush(new Review(user, title, repository.canonicalUrl(),
                repository.owner(), repository.repository(), null));
        eventPublisher.publishEvent(new ReviewSubmittedEvent(review.getId()));
        return new CreateReviewResponse(review.getId(), review.getTitle(), review.getStatus(),
                review.getCreatedAt(), 0, List.of());
    }

    @Transactional
    public void attachGitHubSources(java.util.UUID reviewId, GitHubRepositorySources repository) {
        Review review = reviews.findById(reviewId)
                .orElseThrow(UserNotFoundException::new);
        if (review.getStatus() != Review.Status.PROCESSING || review.getSourceRepositoryUrl() == null) {
            throw new IllegalStateException("Review is not awaiting GitHub source acquisition");
        }
        validateFileCount(repository.files().size());
        validateUniquePaths(repository.files());
        review.setResolvedRepositoryMetadata(repository.owner(), repository.repository(), repository.defaultBranch());
        for (SourceFile source : repository.files()) {
            reviewFiles.save(new ReviewFile(review, source.relativePath(), source.originalFilename(),
                    source.language(), source.fileSize(), source.lineCount()));
        }
        java.nio.file.Path stagingDirectory = sourceStager.store(review.getId(), repository.files());
        review.setSourceStagingPath(stagingDirectory.toString());
        reviews.save(review);
        eventPublisher.publishEvent(new ReviewSourceStagedEvent(review.getId(), stagingDirectory));
    }

    private void validateFileCount(int count) {
        if (count > maximumAcceptedFiles) {
            throw new IllegalArgumentException("Maximum accepted source file count is " + maximumAcceptedFiles);
        }
    }

    private void validateUniquePaths(List<SourceFile> sourceFiles) {
        Set<String> paths = new HashSet<>();
        for (SourceFile source : sourceFiles) {
            if (!paths.add(source.relativePath())) {
                throw new IllegalArgumentException("Duplicate source file path: " + source.relativePath());
            }
        }
    }

    private SourceFile createSourceFile(String filename, String content) {
        String language = sourceFileValidator.detectLanguage(filename);
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        return new SourceFile(
                filename,
                filename.substring(filename.lastIndexOf('/') + 1),
                language,
                content,
                bytes.length,
                sourceFileValidator.countLines(content));
    }

    private String resolveTitle(String requestedTitle, List<SourceFile> accepted) {
        if (requestedTitle != null && !requestedTitle.isBlank()) {
            return requestedTitle.trim();
        }
        if (accepted.size() == 1) {
            return accepted.getFirst().originalFilename();
        }
        return accepted.size() + " source files";
    }

    private CreateReviewResponse persistSubmission(
            AuthenticatedUser principal, String title, List<SourceFile> accepted) {
        validateUniquePaths(accepted);
        User user = users.findById(principal.userId())
                .orElseThrow(UserNotFoundException::new);

        Review review = reviews.saveAndFlush(new Review(user, title));
        List<SubmittedFileResponse> fileResponses = new ArrayList<>(accepted.size());

        for (SourceFile source : accepted) {
            ReviewFile saved = reviewFiles.save(new ReviewFile(
                    review,
                    source.relativePath(),
                    source.originalFilename(),
                    source.language(),
                    source.fileSize(),
                    source.lineCount()));
            fileResponses.add(new SubmittedFileResponse(
                    saved.getRelativePath(),
                    saved.getFilename(),
                    saved.getLanguage(),
                    saved.getFileSize(),
                    saved.getLinesOfCode()));
        }

        java.nio.file.Path stagingDirectory = sourceStager.store(review.getId(), accepted);
        review.setSourceStagingPath(stagingDirectory.toString());
        reviews.save(review);
        eventPublisher.publishEvent(new ReviewSourceStagedEvent(review.getId(), stagingDirectory));
        eventPublisher.publishEvent(new ReviewSubmittedEvent(review.getId()));

        return new CreateReviewResponse(
                review.getId(),
                review.getTitle(),
                review.getStatus(),
                review.getCreatedAt(),
                fileResponses.size(),
                fileResponses);
    }
}
