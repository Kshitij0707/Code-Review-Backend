package com.kshitij.aicodereview.submission.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.fileprocessing.service.ReviewSourceStager;
import com.kshitij.aicodereview.fileprocessing.service.ZipSourceProcessor;
import com.kshitij.aicodereview.fileprocessing.validation.SourceFileValidator;
import com.kshitij.aicodereview.review.entity.Review;
import com.kshitij.aicodereview.review.entity.ReviewFile;
import com.kshitij.aicodereview.review.repository.ReviewFileRepository;
import com.kshitij.aicodereview.review.repository.ReviewRepository;
import com.kshitij.aicodereview.submission.dto.CreateReviewResponse;
import com.kshitij.aicodereview.submission.dto.PastedCodeRequest;
import com.kshitij.aicodereview.user.entity.User;
import com.kshitij.aicodereview.user.repository.UserRepository;
import java.time.Instant;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class SubmissionServiceTests {

    @Mock
    private UserRepository users;
    @Mock
    private ReviewRepository reviews;
    @Mock
    private ReviewFileRepository reviewFiles;
    @Mock
    private ZipSourceProcessor zipSourceProcessor;
    @Mock
    private ReviewSourceStager sourceStager;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SubmissionService submissionService;
    private AuthenticatedUser principal;
    private User user;

    @BeforeEach
    void setUp() {
        principal = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), "USER", Instant.now().plusSeconds(3600));
        user = new User("Person", "person@example.com", "hash");

        submissionService = new SubmissionService(
                users,
                reviews,
                reviewFiles,
                new SourceFileValidator(2097152),
                zipSourceProcessor,
                sourceStager,
                eventPublisher,
                500);
    }

    @Test
    void submitsPastedJavaCodeAndPersistsReviewFileMetadata() {
        stubSourceStaging();
        when(users.findById(principal.userId())).thenReturn(Optional.of(user));
        when(reviews.saveAndFlush(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(reviewFiles.save(any(ReviewFile.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateReviewResponse response = submissionService.submitPastedCode(
                principal,
                new PastedCodeRequest("Java service", "Main.java", "class Main {}\n"));

        assertEquals("Java service", response.title());
        assertEquals(Review.Status.PENDING, response.status());
        assertEquals(1, response.acceptedFileCount());
        assertEquals("JAVA", response.files().getFirst().language());
    }

    @Test
    void submitsMultipleMultipartFiles() {
        stubSourceStaging();
        when(users.findById(principal.userId())).thenReturn(Optional.of(user));
        when(reviews.saveAndFlush(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(reviewFiles.save(any(ReviewFile.class))).thenAnswer(invocation -> invocation.getArgument(0));

        List<MockMultipartFile> files = List.of(
                new MockMultipartFile("files", "Main.java", "text/plain", "class Main {}".getBytes()),
                new MockMultipartFile("files", "app.py", "text/plain", "print('ok')".getBytes()));

        CreateReviewResponse response = submissionService.submitFiles(principal, "My project", files.stream()
                .map(file -> (org.springframework.web.multipart.MultipartFile) file)
                .toList());

        assertEquals(2, response.acceptedFileCount());
        assertEquals("My project", response.title());
    }

    @Test
    void rejectsUnsupportedMultipartFile() {
        MockMultipartFile file = new MockMultipartFile("files", "image.png", "image/png", new byte[]{1, 2, 3});

        assertThrows(IllegalArgumentException.class,
                () -> submissionService.submitFiles(principal, null, List.of(file)));
    }

    @Test
    void persistsZipProcessorSourceFilesThroughCommonReviewFlow() {
        stubSourceStaging();
        when(users.findById(principal.userId())).thenReturn(Optional.of(user));
        when(reviews.saveAndFlush(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(reviewFiles.save(any(ReviewFile.class))).thenAnswer(invocation -> invocation.getArgument(0));
        MockMultipartFile archive = new MockMultipartFile("file", "project.zip", "application/zip", new byte[]{1});
        when(zipSourceProcessor.process(archive)).thenReturn(List.of(
                new SourceFile("src/Main.java", "Main.java", "JAVA", "class Main {}", 13, 1)));

        CreateReviewResponse response = submissionService.submitZip(principal, "ZIP project", archive);

        assertEquals("ZIP project", response.title());
        assertEquals(1, response.acceptedFileCount());
        assertEquals("src/Main.java", response.files().getFirst().relativePath());
    }

    private void stubSourceStaging() {
        when(sourceStager.store(any(UUID.class), any())).thenReturn(Path.of(System.getProperty("java.io.tmpdir"), "review-test"));
    }
}
