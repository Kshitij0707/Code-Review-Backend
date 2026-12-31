package com.kshitij.aicodereview.github.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kshitij.aicodereview.fileprocessing.service.ZipSourceProcessor;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;

class GitHubRepositorySourceProviderTests {

    @TempDir
    Path tempDirectory;

    @Test
    void acceptsOnlyCanonicalPublicGitHubRepositoryUrls() {
        GitHubRepositorySourceProvider provider = provider(mock(HttpClient.class), 1024);
        var repository = provider.parseRepositoryUrl("https://github.com/acme/widget.git");

        assertEquals("acme", repository.owner());
        assertEquals("widget", repository.repository());
        assertEquals("https://github.com/acme/widget", repository.canonicalUrl());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(GitHubRepositoryException.class,
                        () -> provider.parseRepositoryUrl("https://github.com.acme.invalid/owner/repo"))
                        .getStatus());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(GitHubRepositoryException.class,
                        () -> provider.parseRepositoryUrl("https://github.com/owner/repo/tree/main"))
                        .getStatus());
    }

    @Test
    void resolvesPublicDefaultBranchAndFiltersArchiveThroughExistingZipProcessor() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenAnswer(invocation -> response(200,
                        "{\"private\":false,\"default_branch\":\"main\"}".getBytes(), Map.of()))
                .thenAnswer(invocation -> response(200, zipWithJavaSource(), Map.of()));

        var repository = provider(client, 1024 * 1024).fetch("https://github.com/acme/widget");

        assertEquals("main", repository.defaultBranch());
        assertEquals("acme", repository.owner());
        assertEquals(1, repository.files().size());
        assertEquals("widget-main/src/Main.java", repository.files().getFirst().relativePath());
        try (var requests = Files.list(tempDirectory)) {
            assertEquals(0, requests.count());
        }
    }

    @Test
    void rejectsPrivateRepositoriesWithoutAttemptingArchiveDownload() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenAnswer(invocation -> response(200,
                        "{\"private\":true,\"default_branch\":\"main\"}".getBytes(), Map.of()));

        GitHubRepositoryException exception = assertThrows(GitHubRepositoryException.class,
                () -> provider(client, 1024).fetch("https://github.com/acme/private"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        verify(client).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void rejectsOversizedArchiveBeforeWritingItToDisk() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenAnswer(invocation -> response(200,
                        "{\"private\":false,\"default_branch\":\"main\"}".getBytes(), Map.of()))
                .thenAnswer(invocation -> response(200, new byte[0], Map.of("Content-Length", List.of("2048"))));

        GitHubRepositoryException exception = assertThrows(GitHubRepositoryException.class,
                () -> provider(client, 1024).fetch("https://github.com/acme/widget"));

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, exception.getStatus());
        try (var files = Files.list(tempDirectory)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void rejectsRedirectsAwayFromExpectedArchiveHost() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenAnswer(invocation -> response(200,
                        "{\"private\":false,\"default_branch\":\"main\"}".getBytes(), Map.of()))
                .thenAnswer(invocation -> response(302, new byte[0], Map.of("Location", List.of("http://127.0.0.1/"))));

        GitHubRepositoryException exception = assertThrows(GitHubRepositoryException.class,
                () -> provider(client, 1024).fetch("https://github.com/acme/widget"));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
        verify(client, org.mockito.Mockito.times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        try (var files = Files.list(tempDirectory)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void mapsNetworkFailureToGatewayError() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IOException("network"));

        GitHubRepositoryException exception = assertThrows(GitHubRepositoryException.class,
                () -> provider(client, 1024).fetch("https://github.com/acme/widget"));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
    }

    private GitHubRepositorySourceProvider provider(HttpClient client, long maximumArchiveBytes) {
        return new GitHubRepositorySourceProvider(new ZipSourceProcessor(
                new com.kshitij.aicodereview.fileprocessing.validation.SourceFileValidator(2 * 1024 * 1024),
                maximumArchiveBytes, 2 * 1024 * 1024, 100 * 1024 * 1024, 500, 5000),
                new ObjectMapper(), client, maximumArchiveBytes, Duration.ofSeconds(2), tempDirectory);
    }

    private HttpResponse<java.io.InputStream> response(int status, byte[] body, Map<String, List<String>> headers) {
        HttpResponse<java.io.InputStream> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.headers()).thenReturn(java.net.http.HttpHeaders.of(headers, (name, value) -> true));
        when(response.body()).thenReturn(new ByteArrayInputStream(body));
        return response;
    }

    private byte[] zipWithJavaSource() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("widget-main/src/Main.java"));
            zip.write("class Main {}".getBytes());
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }
}


