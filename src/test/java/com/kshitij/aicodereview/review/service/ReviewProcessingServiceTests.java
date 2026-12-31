package com.kshitij.aicodereview.review.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.ai.review.exception.AiReviewException;
import com.kshitij.aicodereview.ai.review.model.CodeReviewResult;
import com.kshitij.aicodereview.ai.review.service.AiCodeReviewService;
import com.kshitij.aicodereview.complexity.model.ComplexityReport;
import com.kshitij.aicodereview.complexity.service.ComplexityAnalysisService;
import com.kshitij.aicodereview.documentation.model.DocumentationGenerationResult;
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
import com.kshitij.aicodereview.staticanalysis.model.StaticAnalysisResult;
import com.kshitij.aicodereview.staticanalysis.service.StaticAnalysisService;
import com.kshitij.aicodereview.submission.service.SubmissionService;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ReviewProcessingServiceTests {

    @Mock
    private ReviewLifecycleService lifecycle;
    @Mock
    private ReviewRepository reviews;
    @Mock
    private ReviewFileRepository reviewFiles;
    @Mock
    private ReviewSourceStager sourceStager;
    @Mock
    private GitHubRepositorySourceProvider githubSources;
    @Mock
    private SubmissionService submissions;
    @Mock
    private StaticAnalysisService staticAnalysis;
    @Mock
    private ComplexityAnalysisService complexityAnalysis;
    @Mock
    private AiCodeReviewService aiReview;
    @Mock
    private DocumentationGenerationService documentation;
    @Mock
    private ReviewResultPersistenceService results;

    private final UUID reviewId = UUID.randomUUID();
    private final Path stagingPath = Path.of(System.getProperty("java.io.tmpdir"), "review-stage-test");
    private ReviewProcessingService service;
    private Review review;
    private StaticAnalysisResult staticResult;
    private ComplexityReport complexity;

    @BeforeEach
    void setUp() {
        service = new ReviewProcessingService(lifecycle, reviews, reviewFiles, sourceStager, githubSources,
                submissions, staticAnalysis, complexityAnalysis, aiReview, documentation, results);
        review = org.mockito.Mockito.mock(Review.class);
        staticResult = new StaticAnalysisResult(List.of(new AnalysisEngineResult(
                "CHECKSTYLE", AnalysisEngineResult.Status.SUCCEEDED, List.of(), null)), null);
        complexity = new ComplexityReport(1, 1, 1, 0, null, 0, null, List.of());
    }

    @Test
    void runsAllPipelineStagesAndMarksReviewPartialWhenAiProviderFails() {
        stubLocalReview();
        when(aiReview.review(any())).thenThrow(new AiReviewException(HttpStatus.SERVICE_UNAVAILABLE, "not configured"));

        service.process(reviewId);

        verify(results).persistStaticAndComplexity(reviewId, staticResult, complexity);
        verify(results).recordExecution(reviewId, "AI_REVIEW", AnalysisEngineResult.Status.FAILED, "not configured");
        verify(results).recordExecution(reviewId, "DOCUMENTATION", AnalysisEngineResult.Status.SUCCEEDED, null);
        verify(sourceStager).delete(stagingPath);
        verify(lifecycle).complete(reviewId, true, "AI review failed");
    }

    @Test
    void completesReviewWhenEveryStageSucceeds() {
        stubLocalReview();
        when(aiReview.review(any())).thenReturn(new CodeReviewResult(List.of()));

        service.process(reviewId);

        verify(results).persistAiFindings(reviewId, List.of());
        verify(lifecycle).complete(reviewId, false, null);
    }

    @Test
    void marksGithubReviewFailedWhenSourceAcquisitionFails() {
        when(lifecycle.begin(reviewId)).thenReturn(Optional.of(review));
        when(review.getSourceRepositoryUrl()).thenReturn("https://github.com/acme/private");
        when(review.getSourceStagingPath()).thenReturn(null);
        when(githubSources.fetch("https://github.com/acme/private")).thenThrow(
                new GitHubRepositoryException(HttpStatus.NOT_FOUND, "Public GitHub repository was not found"));

        service.process(reviewId);

        verify(results).recordExecution(reviewId, "GITHUB_SOURCE", AnalysisEngineResult.Status.FAILED,
                "Public GitHub repository was not found");
        verify(lifecycle).fail(reviewId, "Public GitHub repository was not found");
        verify(staticAnalysis, never()).analyze(anyList());
    }

    @Test
    void ignoresReviewThatIsNoLongerPending() {
        when(lifecycle.begin(reviewId)).thenReturn(Optional.empty());

        service.process(reviewId);

        verify(staticAnalysis, never()).analyze(anyList());
        verify(sourceStager, never()).load(any(), anyList());
    }

    @Test
    void marksReviewPartialWhenAStaticEngineFailsButCoreResultsPersist() {
        stubLocalReview();
        staticResult = new StaticAnalysisResult(List.of(new AnalysisEngineResult(
                "PMD", AnalysisEngineResult.Status.FAILED, List.of(), "PMD analysis failed")), null);
        SourceFile source = new SourceFile("src/Main.java", "Main.java", "JAVA", "class Main {}", 13, 1);
        when(staticAnalysis.analyze(List.of(source))).thenReturn(staticResult);
        when(aiReview.review(any())).thenReturn(new CodeReviewResult(List.of()));

        service.process(reviewId);

        verify(results).persistStaticAndComplexity(reviewId, staticResult, complexity);
        verify(lifecycle).complete(reviewId, true, "PMD analysis failed");
    }

    private void stubLocalReview() {
        SourceFile source = new SourceFile("src/Main.java", "Main.java", "JAVA", "class Main {}", 13, 1);
        ReviewFile reviewFile = org.mockito.Mockito.mock(ReviewFile.class);
        when(review.getSourceRepositoryUrl()).thenReturn(null);
        when(review.getSourceStagingPath()).thenReturn(stagingPath.toString());
        when(lifecycle.begin(reviewId)).thenReturn(Optional.of(review));
        when(reviewFiles.findAllByReview_Id(reviewId)).thenReturn(List.of(reviewFile));
        when(sourceStager.load(stagingPath, List.of(reviewFile))).thenReturn(List.of(source));
        when(staticAnalysis.analyze(List.of(source))).thenReturn(staticResult);
        when(complexityAnalysis.analyze(List.of(source))).thenReturn(complexity);
        when(documentation.generate(reviewId, List.of(source), List.of()))
                .thenReturn(new DocumentationGenerationResult(List.of()));
    }
}

