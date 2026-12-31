package com.kshitij.aicodereview.ai.review.service;

import com.kshitij.aicodereview.ai.review.dto.AiReviewRequest;
import com.kshitij.aicodereview.ai.review.exception.AiReviewException;
import com.kshitij.aicodereview.ai.review.model.CodeReviewResult;
import com.kshitij.aicodereview.ai.review.provider.CodeReviewProvider;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.fileprocessing.validation.SourceFileValidator;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding.Severity;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AiCodeReviewService {

    private final CodeReviewProvider provider;
    private final SourceFileValidator sourceFileValidator;
    private final int maximumFiles;
    private final int maximumTotalCharacters;

    public AiCodeReviewService(
            CodeReviewProvider provider,
            SourceFileValidator sourceFileValidator,
            @Value("${app.ai.max-files:10}") int maximumFiles,
            @Value("${app.ai.max-total-characters:100000}") int maximumTotalCharacters) {
        this.provider = provider;
        this.sourceFileValidator = sourceFileValidator;
        this.maximumFiles = maximumFiles;
        this.maximumTotalCharacters = maximumTotalCharacters;
    }

    public CodeReviewResult review(AiReviewRequest request) {
        if (request.files().size() > maximumFiles) {
            throw new AiReviewException(HttpStatus.PAYLOAD_TOO_LARGE, "AI review file count exceeds configured limit");
        }

        Set<String> paths = new HashSet<>();
        int totalCharacters = 0;
        for (AiReviewRequest.SourceFileInput file : request.files()) {
            String path = sourceFileValidator.validateFilename(file.path());
            if (!paths.add(path)) {
                throw new IllegalArgumentException("Duplicate source file path: " + path);
            }
            String detectedLanguage = sourceFileValidator.detectLanguage(path);
            if (!detectedLanguage.equalsIgnoreCase(file.language())) {
                throw new IllegalArgumentException("Declared language does not match source file extension: " + path);
            }
            byte[] bytes = file.content().getBytes(StandardCharsets.UTF_8);
            sourceFileValidator.validateAndDecode(bytes, path);
            totalCharacters += file.content().length();
            if (totalCharacters > maximumTotalCharacters) {
                throw new AiReviewException(HttpStatus.PAYLOAD_TOO_LARGE, "AI review content exceeds configured limit");
            }
        }

        List<SourceFile> sources = request.files().stream()
                .map(file -> createSourceFile(file.path(), file.content()))
                .toList();
        List<AnalysisFinding> issues = request.staticIssues() == null
                ? List.of()
                : request.staticIssues().stream().map(this::toAnalysisFinding).toList();
        return provider.review(sources, issues);
    }

    private SourceFile createSourceFile(String path, String content) {
        String canonicalPath = sourceFileValidator.validateFilename(path);
        return new SourceFile(
                canonicalPath,
                canonicalPath.substring(canonicalPath.lastIndexOf('/') + 1),
                sourceFileValidator.detectLanguage(canonicalPath),
                content,
                content.getBytes(StandardCharsets.UTF_8).length,
                sourceFileValidator.countLines(content));
    }

    private AnalysisFinding toAnalysisFinding(AiReviewRequest.StaticIssueInput issue) {
        Severity severity;
        try {
            severity = issue.severity() == null ? Severity.INFO
                    : Severity.valueOf(issue.severity().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported static issue severity");
        }
        return new AnalysisFinding(
                issue.file(),
                issue.lineNumber(),
                severity,
                issue.category() == null ? "STATIC" : issue.category(),
                "STATIC_ANALYSIS",
                null,
                issue.title() == null ? "Static analysis issue" : issue.title(),
                issue.description() == null ? "" : issue.description());
    }
}
