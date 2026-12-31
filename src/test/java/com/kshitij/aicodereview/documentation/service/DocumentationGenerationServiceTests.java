package com.kshitij.aicodereview.documentation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.documentation.entity.GeneratedDocumentation;
import com.kshitij.aicodereview.documentation.exception.DocumentationGenerationException;
import com.kshitij.aicodereview.documentation.model.DocumentationBundle;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class DocumentationGenerationServiceTests {

    @Mock
    private DocumentationProvider provider;
    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private ReviewFileRepository reviewFileRepository;
    @Mock
    private GeneratedDocumentationRepository documentationRepository;

    private final UUID reviewId = UUID.randomUUID();
    private final Review review = org.mockito.Mockito.mock(Review.class);
    private final ReviewFile reviewFile = new ReviewFile(
            review, "src/Main.java", "Main.java", "JAVA", 48, 3);
    private final SourceFile source = new SourceFile(
            "src/Main.java", "Main.java", "JAVA", "package sample; class Main { void run() {} }", 48, 1);
    private DocumentationGenerationService service;

    @BeforeEach
    void setUp() {
        service = new DocumentationGenerationService(provider, new JavaParserAnalyzer(), reviewRepository,
                reviewFileRepository, documentationRepository);
    }

    @Test
    void generatesJavaSymbolDocsAndPersistsReviewAndFileAssociations() {
        DocumentationBundle bundle = new DocumentationBundle(List.of(
                new DocumentationItem(DocumentationScope.PROJECT, null, null, "MARKDOWN", "Project overview."),
                new DocumentationItem(DocumentationScope.TYPE, "src/Main.java", "sample.Main",
                        "JAVADOC", "/** Main type. */"),
                new DocumentationItem(DocumentationScope.CALLABLE, "src/Main.java", "sample.Main#void run()",
                        "JAVADOC", "/** Runs the operation. */")));
        when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(review));
        when(reviewFileRepository.findAllByReview_Id(reviewId)).thenReturn(List.of(reviewFile));
        when(provider.generate(anyList(), any(), anyList())).thenReturn(bundle);

        var result = service.generate(reviewId, List.of(source), List.of());

        assertEquals(3, result.documents().size());
        ArgumentCaptor<Iterable<GeneratedDocumentation>> saved = ArgumentCaptor.captor();
        verify(documentationRepository).saveAll(saved.capture());
        List<GeneratedDocumentation> documents = StreamSupport.stream(saved.getValue().spliterator(), false).toList();
        assertEquals(3, documents.size());
        assertNull(documents.getFirst().getReviewFile());
        assertEquals(DocumentationScope.PROJECT, documents.getFirst().getScope());
        assertEquals(reviewFile, documents.get(1).getReviewFile());
        assertEquals(reviewFile, documents.get(2).getReviewFile());
        assertEquals(review, documents.getFirst().getReview());

        ArgumentCaptor<com.kshitij.aicodereview.staticanalysis.javaparser.JavaStructureResult> structure =
                ArgumentCaptor.forClass(com.kshitij.aicodereview.staticanalysis.javaparser.JavaStructureResult.class);
        verify(provider).generate(anyList(), structure.capture(), anyList());
        assertEquals("sample.Main", structure.getValue().types().getFirst().qualifiedName());
    }

    @Test
    void rejectsSourceFilesNotAssociatedWithTheReviewBeforeCallingProvider() {
        SourceFile unrelated = new SourceFile("other/Other.java", "Other.java", "JAVA", "class Other {}", 13, 1);
        when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(review));
        when(reviewFileRepository.findAllByReview_Id(reviewId)).thenReturn(List.of(reviewFile));

        DocumentationGenerationException exception = assertThrows(DocumentationGenerationException.class,
                () -> service.generate(reviewId, List.of(unrelated), List.of()));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(provider, never()).generate(anyList(), any(), anyList());
        verify(documentationRepository, never()).saveAll(any());
    }

    @Test
    void reportsMissingReview() {
        UUID unknownReviewId = UUID.randomUUID();
        when(reviewRepository.findById(unknownReviewId)).thenReturn(Optional.empty());

        DocumentationGenerationException exception = assertThrows(DocumentationGenerationException.class,
                () -> service.generate(unknownReviewId, List.of(source), List.of()));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        verify(provider, never()).generate(anyList(), any(), anyList());
    }
}


