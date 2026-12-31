package com.kshitij.aicodereview.github.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.fileprocessing.service.ZipSourceProcessor;
import com.kshitij.aicodereview.github.model.GitHubRepositoryAddress;
import com.kshitij.aicodereview.github.model.GitHubRepositorySources;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class GitHubRepositorySourceProvider {

    private static final int MAX_METADATA_BYTES = 1_048_576;
    private static final int MAX_REDIRECTS = 3;

    private final ZipSourceProcessor zipSourceProcessor;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final long maximumArchiveBytes;
    private final Duration requestTimeout;
    private final Path temporaryDirectory;

    @Autowired
    public GitHubRepositorySourceProvider(
            ZipSourceProcessor zipSourceProcessor,
            ObjectMapper objectMapper,
            @Value("${app.github.max-archive-bytes:26214400}") long maximumArchiveBytes,
            @Value("${app.github.connect-timeout-ms:5000}") long connectTimeoutMs,
            @Value("${app.github.request-timeout-ms:30000}") long requestTimeoutMs,
            @Value("${app.github.temp-directory:${java.io.tmpdir}}") String temporaryDirectory) {
        this(zipSourceProcessor, objectMapper,
                HttpClient.newBuilder().connectTimeout(Duration.ofMillis(connectTimeoutMs))
                        .followRedirects(HttpClient.Redirect.NEVER).build(),
                maximumArchiveBytes, Duration.ofMillis(requestTimeoutMs), resolveTemporaryDirectory(temporaryDirectory));
    }

    GitHubRepositorySourceProvider(
            ZipSourceProcessor zipSourceProcessor,
            ObjectMapper objectMapper,
            HttpClient httpClient,
            long maximumArchiveBytes,
            Duration requestTimeout,
            Path temporaryDirectory) {
        this.zipSourceProcessor = zipSourceProcessor;
        this.objectMapper = objectMapper;
        this.maximumArchiveBytes = maximumArchiveBytes;
        this.requestTimeout = requestTimeout;
        this.temporaryDirectory = temporaryDirectory.toAbsolutePath().normalize();
        this.httpClient = httpClient;
    }

    public GitHubRepositorySources fetch(String submittedUrl) {
        GitHubRepositoryAddress repository = parseRepositoryUrl(submittedUrl);
        JsonNode metadata = fetchMetadata(repository);
        if (metadata.path("private").asBoolean(true)) {
            throw new GitHubRepositoryException(HttpStatus.NOT_FOUND, "Public GitHub repository was not found");
        }
        String defaultBranch = metadata.path("default_branch").asText("");
        if (defaultBranch.isBlank() || defaultBranch.length() > 255) {
            throw new GitHubRepositoryException(HttpStatus.BAD_GATEWAY, "GitHub repository metadata is invalid");
        }

        Path archive = null;
        try {
            Files.createDirectories(temporaryDirectory);
            archive = Files.createTempFile(temporaryDirectory, "github-source-", ".zip");
            downloadArchive(repository, defaultBranch, archive);
            List<SourceFile> files = zipSourceProcessor.process(archive);
            return new GitHubRepositorySources(
                    repository.canonicalUrl(), repository.owner(), repository.repository(), defaultBranch, files);
        } catch (GitHubRepositoryException exception) {
            throw exception;
        } catch (HttpTimeoutException exception) {
            throw new GitHubRepositoryException(HttpStatus.GATEWAY_TIMEOUT, "GitHub repository metadata request timed out");
        } catch (IOException exception) {
            throw new GitHubRepositoryException(HttpStatus.BAD_GATEWAY,
                    "GitHub repository archive could not be processed");
        } finally {
            if (archive != null) {
                try {
                    Files.deleteIfExists(archive);
                } catch (IOException ignored) {
                    // Temporary archive cleanup is best-effort; do not mask the submission result.
                }
            }
        }
    }

    public GitHubRepositoryAddress parseRepositoryUrl(String submittedUrl) {
        if (submittedUrl == null || submittedUrl.isBlank()) {
            throw new GitHubRepositoryException(HttpStatus.BAD_REQUEST, "A public GitHub repository URL is required");
        }
        try {
            URI uri = URI.create(submittedUrl.trim());
            String host = uri.getHost();
            String path = uri.getPath();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null
                    || !"github.com".equalsIgnoreCase(host) || uri.getPort() != -1
                    || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                    || path == null) {
                throw invalidRepositoryUrl();
            }
            String normalizedPath = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
            String[] segments = normalizedPath.substring(1).split("/", -1);
            if (segments.length != 2 || !validSegment(segments[0])) {
                throw invalidRepositoryUrl();
            }
            String name = segments[1].endsWith(".git")
                    ? segments[1].substring(0, segments[1].length() - 4)
                    : segments[1];
            if (!validSegment(name)) {
                throw invalidRepositoryUrl();
            }
            return new GitHubRepositoryAddress(segments[0], name,
                    "https://github.com/" + segments[0] + "/" + name);
        } catch (IllegalArgumentException exception) {
            throw invalidRepositoryUrl();
        }
    }

    private boolean validSegment(String segment) {
        return segment != null && !segment.isBlank() && segment.length() <= 100
                && !segment.equals(".") && !segment.equals("..")
                && segment.matches("[A-Za-z0-9_.-]+");
    }

    private JsonNode fetchMetadata(GitHubRepositoryAddress repository) {
        URI metadataUri = URI.create("https://api.github.com/repos/" + repository.owner() + "/" + repository.repository());
        HttpRequest request = HttpRequest.newBuilder(metadataUri)
                .timeout(requestTimeout)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "AiCodeReview")
                .GET()
                .build();
        try {
            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                closeQuietly(response.body());
                HttpStatus status = response.statusCode() == 429 || response.statusCode() == 403
                        ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.NOT_FOUND;
                throw new GitHubRepositoryException(status,
                        status == HttpStatus.TOO_MANY_REQUESTS
                                ? "GitHub rate limit reached" : "Public GitHub repository was not found");
            }
            byte[] body = readBounded(response.body(), MAX_METADATA_BYTES);
            return objectMapper.readTree(body);
        } catch (GitHubRepositoryException exception) {
            throw exception;
        } catch (HttpTimeoutException exception) {
            throw new GitHubRepositoryException(HttpStatus.GATEWAY_TIMEOUT,
                    "GitHub repository metadata request timed out");
        } catch (IOException exception) {
            throw new GitHubRepositoryException(HttpStatus.BAD_GATEWAY, "GitHub repository metadata is unavailable");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new GitHubRepositoryException(HttpStatus.GATEWAY_TIMEOUT, "GitHub request was interrupted");
        }
    }

    private void downloadArchive(GitHubRepositoryAddress repository, String branch, Path destination) throws IOException {
        String encodedBranch = URLEncoder.encode(branch, StandardCharsets.UTF_8).replace("+", "%20");
        URI currentUri = URI.create("https://codeload.github.com/" + repository.owner() + "/"
                + repository.repository() + "/zip/refs/heads/" + encodedBranch);
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            validateArchiveUri(currentUri);
            HttpRequest request = HttpRequest.newBuilder(currentUri)
                    .timeout(requestTimeout)
                    .header("User-Agent", "AiCodeReview")
                    .GET()
                    .build();
            HttpResponse<InputStream> response;
            try {
                response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            } catch (HttpTimeoutException exception) {
                throw new GitHubRepositoryException(HttpStatus.GATEWAY_TIMEOUT, "GitHub archive request timed out");
            } catch (IOException exception) {
                throw new GitHubRepositoryException(HttpStatus.BAD_GATEWAY, "GitHub repository archive is unavailable");
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new GitHubRepositoryException(HttpStatus.GATEWAY_TIMEOUT, "GitHub archive request was interrupted");
            }
            if (response.statusCode() >= 300 && response.statusCode() < 400) {
                closeQuietly(response.body());
                String location = response.headers().firstValue("Location").orElseThrow(() ->
                        new GitHubRepositoryException(HttpStatus.BAD_GATEWAY, "GitHub archive redirect is invalid"));
                currentUri = currentUri.resolve(location);
                if (redirect == MAX_REDIRECTS) {
                    throw new GitHubRepositoryException(HttpStatus.BAD_GATEWAY, "Too many GitHub archive redirects");
                }
                continue;
            }
            if (response.statusCode() != 200) {
                closeQuietly(response.body());
                HttpStatus status = response.statusCode() == 429 || response.statusCode() == 403
                        ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_GATEWAY;
                throw new GitHubRepositoryException(status,
                        status == HttpStatus.TOO_MANY_REQUESTS
                                ? "GitHub rate limit reached" : "GitHub repository archive is unavailable");
            }
            long declaredLength = response.headers().firstValueAsLong("Content-Length").orElse(-1);
            if (declaredLength > maximumArchiveBytes) {
                closeQuietly(response.body());
                throw new GitHubRepositoryException(HttpStatus.PAYLOAD_TOO_LARGE,
                        "GitHub repository archive exceeds the download limit");
            }
            try (InputStream input = response.body(); var output = Files.newOutputStream(destination)) {
                byte[] buffer = new byte[8192];
                long total = 0;
                int read;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > maximumArchiveBytes) {
                        throw new GitHubRepositoryException(HttpStatus.PAYLOAD_TOO_LARGE,
                                "GitHub repository archive exceeds the download limit");
                    }
                    output.write(buffer, 0, read);
                }
            }
            return;
        }
    }

    private void validateArchiveUri(URI uri) {
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || !"codeload.github.com".equalsIgnoreCase(uri.getHost())
                || uri.getPort() != -1 || uri.getUserInfo() != null) {
            throw new GitHubRepositoryException(HttpStatus.BAD_GATEWAY,
                    "GitHub archive redirected to an untrusted host");
        }
    }

    private byte[] readBounded(InputStream input, int limit) throws IOException {
        try (InputStream body = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = body.read(buffer)) != -1) {
                if (output.size() + read > limit) {
                    throw new GitHubRepositoryException(HttpStatus.BAD_GATEWAY,
                            "GitHub repository metadata exceeds the response limit");
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private void closeQuietly(InputStream input) {
        try {
            input.close();
        } catch (IOException ignored) {
            // Closing a rejected response must not replace the original submission failure.
        }
    }

    private GitHubRepositoryException invalidRepositoryUrl() {
        return new GitHubRepositoryException(HttpStatus.BAD_REQUEST,
                "Only canonical public GitHub repository URLs are accepted");
    }

    private static Path resolveTemporaryDirectory(String configuredDirectory) {
        return configuredDirectory == null || configuredDirectory.isBlank()
                ? Path.of(System.getProperty("java.io.tmpdir"))
                : Path.of(configuredDirectory);
    }
}









