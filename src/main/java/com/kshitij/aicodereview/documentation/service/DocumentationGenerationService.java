package com.kshitij.aicodereview.documentation.service;

import com.kshitij.aicodereview.documentation.entity.GeneratedDocumentation;
import com.kshitij.aicodereview.documentation.exception.DocumentationGenerationException;
import com.kshitij.aicodereview.documentation.model.DocumentationBundle;
import com.kshitij.aicodereview.documentation.model.DocumentationGenerationResult;
import com.kshitij.aicodereview.documentation.model.DocumentationItem;
import com.kshitij.aicodereview.documentation.model.DocumentationScope;
import com.kshitij.aicodereview.documentation.provider.DocumentationProvider;
import com.kshitij.aicodereview.documentation.repository.GeneratedDocumentationRepository;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.entity.ReviewFile;
import com.kshitij.aicodereview.review.repository.ReviewFileRepository;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import com.kshitij.aicodereview.staticanalysis.javaparser.JavaParserAnalyzer;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class DocumentationGenerationService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentationGenerationService.class);

    private final DocumentationProvider provider;
    private final JavaParserAnalyzer javaParserAnalyzer;
    private final ReviewRepository reviewRepository;
    private final ReviewFileRepository reviewFileRepository;
    private final GeneratedDocumentationRepository documentationRepository;

    public DocumentationGenerationService(
            DocumentationProvider provider,
            JavaParserAnalyzer javaParserAnalyzer,
            ReviewRepository reviewRepository,
            ReviewFileRepository reviewFileRepository,
            GeneratedDocumentationRepository documentationRepository) {
        this.provider = provider;
        this.javaParserAnalyzer = javaParserAnalyzer;
        this.reviewRepository = reviewRepository;
        this.reviewFileRepository = reviewFileRepository;
        this.documentationRepository = documentationRepository;
    }

    public DocumentationGenerationResult generate(
            UUID reviewId, List<SourceFile> sourceFiles, List<AnalysisFinding> analysisContext) {
        if (reviewId == null || sourceFiles == null || sourceFiles.isEmpty()
                || sourceFiles.stream().anyMatch(file -> file == null || file.relativePath() == null)) {
            throw new DocumentationGenerationException(HttpStatus.BAD_REQUEST, "Review and source files are required");
        }
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new DocumentationGenerationException(HttpStatus.NOT_FOUND, "Review was not found"));
        Map<String, ReviewFile> reviewFiles = reviewFileRepository.findAllByReview_Id(reviewId).stream()
                .collect(Collectors.toMap(ReviewFile::getRelativePath, Function.identity()));
        if (sourceFiles.stream().anyMatch(file -> !reviewFiles.containsKey(file.relativePath()))) {
            throw new DocumentationGenerationException(
                    HttpStatus.BAD_REQUEST, "Source file does not belong to the requested review");
        }

        long parseStartedAt = System.nanoTime();
        var structure = javaParserAnalyzer.analyze(sourceFiles);
        logger.info("Review {} documentation structure analysis completed in {} ms (files={}, types={}, callables={}, parseErrors={})",
                reviewId, elapsedMillis(parseStartedAt), sourceFiles.size(), structure.types().size(),
                structure.callables().size(), structure.parseErrors().size());

        long providerStartedAt = System.nanoTime();
        DocumentationBundle bundle;
        try {
            bundle = provider.generate(
                    List.copyOf(sourceFiles), structure,
                    analysisContext == null ? List.of() : List.copyOf(analysisContext));
        } finally {
            logger.info("Review {} documentation provider completed in {} ms", reviewId,
                    elapsedMillis(providerStartedAt));
        }
        List<GeneratedDocumentation> persisted = bundle.documents().stream()
                .map(item -> toEntity(review, reviewFiles, item))
                .toList();
        long persistenceStartedAt = System.nanoTime();
        documentationRepository.saveAll(persisted);
        logger.info("Review {} documentation persistence completed in {} ms (documents={})", reviewId,
                elapsedMillis(persistenceStartedAt), persisted.size());
        return new DocumentationGenerationResult(bundle.documents());
    }

    private long elapsedMillis(long startedAt) {
        return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
    }

    private GeneratedDocumentation toEntity(
            Review review, Map<String, ReviewFile> reviewFiles, DocumentationItem item) {
        ReviewFile reviewFile = item.scope() == DocumentationScope.PROJECT ? null : reviewFiles.get(item.file());
        if (item.scope() != DocumentationScope.PROJECT && reviewFile == null) {
            throw new DocumentationGenerationException(
                    HttpStatus.BAD_GATEWAY, "Documentation references an unsubmitted review file");
        }
        return new GeneratedDocumentation(
                review, reviewFile, item.scope(), item.symbol(), item.format(), item.content());
    }
}

