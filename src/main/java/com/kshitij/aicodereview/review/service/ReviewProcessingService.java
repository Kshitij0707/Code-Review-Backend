package com.kshitij.aicodereview.review.service;

import com.kshitij.aicodereview.ai.review.dto.AiReviewRequest;
import com.kshitij.aicodereview.ai.review.exception.AiReviewException;
import com.kshitij.aicodereview.ai.review.service.AiCodeReviewService;
import com.kshitij.aicodereview.complexity.service.ComplexityAnalysisService;
import com.kshitij.aicodereview.documentation.exception.DocumentationGenerationException;
import com.kshitij.aicodereview.documentation.service.DocumentationGenerationService;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.fileprocessing.service.ReviewSourceStager;
import com.kshitij.aicodereview.github.service.GitHubRepositorySourceProvider;
import com.kshitij.aicodereview.github.service.GitHubRepositoryException;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.entity.ReviewFile;
import com.kshitij.aicodereview.review.repository.ReviewFileRepository;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding;
import com.kshitij.aicodereview.staticanalysis.service.StaticAnalysisService;
import com.kshitij.aicodereview.submission.service.SubmissionService;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ReviewProcessingService {

    private static final Logger logger = LoggerFactory.getLogger(ReviewProcessingService.class);

    private final ReviewLifecycleService lifecycle;
    private final ReviewRepository reviews;
    private final ReviewFileRepository reviewFiles;
    private final ReviewSourceStager sourceStager;
    private final GitHubRepositorySourceProvider githubSources;
    private final SubmissionService submissions;
    private final StaticAnalysisService staticAnalysis;
    private final ComplexityAnalysisService complexityAnalysis;
    private final AiCodeReviewService aiReview;
    private final DocumentationGenerationService documentation;
    private final ReviewResultPersistenceService results;

    public ReviewProcessingService(
            ReviewLifecycleService lifecycle,
            ReviewRepository reviews,
            ReviewFileRepository reviewFiles,
            ReviewSourceStager sourceStager,
            GitHubRepositorySourceProvider githubSources,
            SubmissionService submissions,
            StaticAnalysisService staticAnalysis,
            ComplexityAnalysisService complexityAnalysis,
            AiCodeReviewService aiReview,
            DocumentationGenerationService documentation,
            ReviewResultPersistenceService results) {
        this.lifecycle = lifecycle;
        this.reviews = reviews;
        this.reviewFiles = reviewFiles;
        this.sourceStager = sourceStager;
        this.githubSources = githubSources;
        this.submissions = submissions;
        this.staticAnalysis = staticAnalysis;
        this.complexityAnalysis = complexityAnalysis;
        this.aiReview = aiReview;
        this.documentation = documentation;
        this.results = results;
    }

    public void process(UUID reviewId) {
        Review review = lifecycle.begin(reviewId).orElse(null);
        if (review == null) {
            return;
        }
        Path stagingDirectory = review.getSourceStagingPath() == null
                ? null : Path.of(review.getSourceStagingPath());
        List<String> partialReasons = new ArrayList<>();
        try {
            if (review.getSourceRepositoryUrl() != null && stagingDirectory == null) {
                try {
                    var repository = githubSources.fetch(review.getSourceRepositoryUrl());
                    submissions.attachGitHubSources(reviewId, repository);
                    results.recordExecution(reviewId, "GITHUB_SOURCE", AnalysisEngineResult.Status.SUCCEEDED, null);
                } catch (GitHubRepositoryException exception) {
                    String message = safeFailure(exception.getMessage());
                    results.recordExecution(reviewId, "GITHUB_SOURCE", AnalysisEngineResult.Status.FAILED, message);
                    lifecycle.fail(reviewId, message);
                    return;
                } catch (RuntimeException exception) {
                    results.recordExecution(reviewId, "GITHUB_SOURCE", AnalysisEngineResult.Status.FAILED,
                            "Repository source acquisition failed");
                    lifecycle.fail(reviewId, "Public GitHub source acquisition failed");
                    return;
                }
                review = reviews.findById(reviewId).orElseThrow();
                stagingDirectory = Path.of(review.getSourceStagingPath());
            }
            List<ReviewFile> fileMetadata = reviewFiles.findAllByReview_Id(reviewId);
            long sourceLoadStartedAt = System.nanoTime();
            List<SourceFile> files = sourceStager.load(stagingDirectory, fileMetadata);
            logger.info("Review {} source loading completed in {} ms (files={})", reviewId,
                    elapsedMillis(sourceLoadStartedAt), files.size());
            if (files.isEmpty()) {
                results.recordExecution(reviewId, "SOURCE_LOAD", AnalysisEngineResult.Status.FAILED,
                        "No source files were available for review");
                lifecycle.fail(reviewId, "No meaningful review result could be produced");
                sourceStager.delete(stagingDirectory);
                return;
            }

            long analysisStartedAt = System.nanoTime();
            var staticResult = staticAnalysis.analyze(files);
            var complexityResult = complexityAnalysis.analyze(files);
            logger.info("Review {} static and complexity analysis completed in {} ms (files={})", reviewId,
                    elapsedMillis(analysisStartedAt), files.size());
            results.persistStaticAndComplexity(reviewId, staticResult, complexityResult);
            staticResult.engines().stream()
                    .filter(engine -> engine.status() == AnalysisEngineResult.Status.FAILED)
                    .forEach(engine -> partialReasons.add(engine.engine() + " analysis failed"));

            long aiReviewStartedAt = System.nanoTime();
            try {
                var aiResult = aiReview.review(toAiRequest(files, staticResult.findings()));
                results.persistAiFindings(reviewId, aiResult.findings());
                results.recordExecution(reviewId, "AI_REVIEW", AnalysisEngineResult.Status.SUCCEEDED, null);
            } catch (AiReviewException exception) {
                results.recordExecution(reviewId, "AI_REVIEW", AnalysisEngineResult.Status.FAILED,
                        safeFailure(exception.getMessage()));
                partialReasons.add("AI review failed");
            } catch (RuntimeException exception) {
                results.recordExecution(reviewId, "AI_REVIEW", AnalysisEngineResult.Status.FAILED,
                        "AI review failed because of an internal error");
                partialReasons.add("AI review failed");
            } finally {
                logger.info("Review {} AI review stage finished in {} ms", reviewId,
                        elapsedMillis(aiReviewStartedAt));
            }

            long documentationStartedAt = System.nanoTime();
            try {
                documentation.generate(reviewId, files, staticResult.findings());
                results.recordExecution(reviewId, "DOCUMENTATION", AnalysisEngineResult.Status.SUCCEEDED, null);
            } catch (DocumentationGenerationException exception) {
                results.recordExecution(reviewId, "DOCUMENTATION", AnalysisEngineResult.Status.FAILED,
                        safeFailure(exception.getMessage()));
                partialReasons.add("Documentation generation failed");
            } catch (RuntimeException exception) {
                results.recordExecution(reviewId, "DOCUMENTATION", AnalysisEngineResult.Status.FAILED,
                        "Documentation generation failed because of an internal error");
                partialReasons.add("Documentation generation failed");
            } finally {
                logger.info("Review {} documentation stage finished in {} ms", reviewId,
                        elapsedMillis(documentationStartedAt));
            }

            sourceStager.delete(stagingDirectory);
            lifecycle.complete(reviewId, !partialReasons.isEmpty(),
                    partialReasons.isEmpty() ? null : String.join("; ", partialReasons));
        } catch (RuntimeException exception) {
            logger.error("Review processing failed for review {}", reviewId, exception);
            sourceStager.delete(stagingDirectory);
            lifecycle.fail(reviewId, "Review processing failed because of an internal error");
        }
    }

    private AiReviewRequest toAiRequest(List<SourceFile> files, List<AnalysisFinding> staticFindings) {
        List<AiReviewRequest.SourceFileInput> sourceInputs = files.stream()
                .map(file -> new AiReviewRequest.SourceFileInput(file.relativePath(), file.language(), file.content()))
                .toList();
        List<AiReviewRequest.StaticIssueInput> issueInputs = staticFindings.stream()
                .map(finding -> new AiReviewRequest.StaticIssueInput(finding.file(), finding.lineNumber(),
                        finding.severity().name(), finding.category(), finding.title(), finding.description()))
                .toList();
        return new AiReviewRequest(sourceInputs, issueInputs);
    }

    private String safeFailure(String message) {
        if (message == null || message.isBlank()) {
            return "The engine reported an error";
        }
        return message.length() > 1900 ? message.substring(0, 1900) : message;
    }

    private long elapsedMillis(long startedAt) {
        return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
    }
}



