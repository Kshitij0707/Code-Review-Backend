package com.kshitij.aicodereview.ai.review.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.ai.review.dto.AiReviewRequest;
import com.kshitij.aicodereview.ai.review.exception.AiReviewException;
import com.kshitij.aicodereview.ai.review.model.CodeReviewResult;
import com.kshitij.aicodereview.ai.review.provider.CodeReviewProvider;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.fileprocessing.validation.SourceFileValidator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AiCodeReviewServiceTests {

    @Mock
    private CodeReviewProvider provider;

    private AiCodeReviewService service;

    @BeforeEach
    void setUp() {
        service = new AiCodeReviewService(provider, new SourceFileValidator(2097152), 3, 1000);
    }

    @Test
    void reviewsSmallJavaAndPythonSourcesWithDetectedLanguages() {
        when(provider.review(anyList(), anyList())).thenReturn(new CodeReviewResult(List.of()));
        AiReviewRequest request = new AiReviewRequest(List.of(
                new AiReviewRequest.SourceFileInput("src/Main.java", "JAVA", "class Main {}"),
                new AiReviewRequest.SourceFileInput("scripts/run.py", "PYTHON", "print('ok')")), List.of());

        service.review(request);

        ArgumentCaptor<List<SourceFile>> sourceFiles = ArgumentCaptor.captor();
        verify(provider).review(sourceFiles.capture(), anyList());
        assertEquals(List.of("JAVA", "PYTHON"),
                sourceFiles.getValue().stream().map(SourceFile::language).toList());
        assertEquals("scripts/run.py", sourceFiles.getValue().get(1).relativePath());
    }

    @Test
    void rejectsDeclaredLanguageThatDoesNotMatchFileExtension() {
        AiReviewRequest request = new AiReviewRequest(List.of(
                new AiReviewRequest.SourceFileInput("Main.java", "PYTHON", "class Main {}")), List.of());

        assertThrows(IllegalArgumentException.class, () -> service.review(request));
    }

    @Test
    void rejectsRequestsAboveConfiguredContentLimitBeforeCallingProvider() {
        AiReviewRequest request = new AiReviewRequest(List.of(
                new AiReviewRequest.SourceFileInput("Main.java", "JAVA", "x".repeat(1001))), List.of());

        assertThrows(AiReviewException.class, () -> service.review(request));
    }
}

