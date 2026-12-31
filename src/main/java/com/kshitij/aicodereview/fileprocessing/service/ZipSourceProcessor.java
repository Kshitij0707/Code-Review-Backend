package com.kshitij.aicodereview.fileprocessing.service;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.fileprocessing.validation.SourceFileValidator;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ZipSourceProcessor {

    private static final int BUFFER_SIZE = 8192;

    private final SourceFileValidator validator;
    private final long maximumArchiveSize;
    private final long maximumIndividualFileSize;
    private final long maximumExtractedTotal;
    private final int maximumAcceptedFiles;
    private final int maximumZipEntries;

    public ZipSourceProcessor(
            SourceFileValidator validator,
            @Value("${app.submission.max-zip-upload:26214400}") long maximumArchiveSize,
            @Value("${app.submission.max-individual-file:2097152}") long maximumIndividualFileSize,
            @Value("${app.submission.max-extracted-total:104857600}") long maximumExtractedTotal,
            @Value("${app.submission.max-accepted-files:500}") int maximumAcceptedFiles,
            @Value("${app.submission.max-zip-entries:5000}") int maximumZipEntries) {
        this.validator = validator;
        this.maximumArchiveSize = maximumArchiveSize;
        this.maximumIndividualFileSize = maximumIndividualFileSize;
        this.maximumExtractedTotal = maximumExtractedTotal;
        this.maximumAcceptedFiles = maximumAcceptedFiles;
        this.maximumZipEntries = maximumZipEntries;
    }

    public List<SourceFile> process(MultipartFile archive) {
        if (archive == null || archive.isEmpty()) {
            throw new IllegalArgumentException("A non-empty ZIP archive is required");
        }
        if (archive.getSize() > maximumArchiveSize) {
            throw new IllegalArgumentException("ZIP archive exceeds the upload size limit");
        }

        try {
            return process(archive.getInputStream());
        } catch (IOException exception) {
            throw new IllegalArgumentException("ZIP archive is invalid or could not be read");
        }
    }

    public List<SourceFile> process(Path archivePath) {
        if (archivePath == null) {
            throw new IllegalArgumentException("A non-empty ZIP archive is required");
        }
        try {
            long archiveSize = Files.size(archivePath);
            if (archiveSize == 0) {
                throw new IllegalArgumentException("A non-empty ZIP archive is required");
            }
            if (archiveSize > maximumArchiveSize) {
                throw new IllegalArgumentException("ZIP archive exceeds the upload size limit");
            }
            return process(Files.newInputStream(archivePath));
        } catch (IOException exception) {
            throw new IllegalArgumentException("ZIP archive is invalid or could not be read");
        }
    }

    private List<SourceFile> process(InputStream archiveInput) {

        List<SourceFile> accepted = new ArrayList<>();
        long extractedBytes = 0;
        int entryCount = 0;
        byte[] buffer = new byte[BUFFER_SIZE];

        try (InputStream input = archiveInput; ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > maximumZipEntries) {
                    throw new IllegalArgumentException("ZIP archive contains too many entries");
                }
                String path = validator.validateRelativePath(entry.getName());
                if (path.length() > 1000) {
                    throw new IllegalArgumentException("ZIP archive contains an entry path that is too long");
                }

                boolean directory = entry.isDirectory();
                String leaf = directory ? "" : path.substring(path.lastIndexOf('/') + 1);
                if (!directory && (leaf.isBlank() || leaf.length() > 255)) {
                    throw new IllegalArgumentException("ZIP archive contains an invalid entry path");
                }

                boolean generated = validator.isGeneratedPath(path);
                boolean supported = !directory && validator.isAllowedExtension(leaf);
                ByteArrayOutputStream content = supported && !generated ? new ByteArrayOutputStream() : null;
                long fileBytes = 0;
                int read;
                while ((read = zip.read(buffer)) != -1) {
                    fileBytes += read;
                    extractedBytes += read;
                    if (fileBytes > maximumIndividualFileSize) {
                        throw new IllegalArgumentException("ZIP entry exceeds the individual file size limit: " + leaf);
                    }
                    if (extractedBytes > maximumExtractedTotal) {
                        throw new IllegalArgumentException("ZIP archive exceeds the total extracted size limit");
                    }
                    if (content != null) {
                        content.write(buffer, 0, read);
                    }
                }
                zip.closeEntry();

                if (content != null) {
                    try {
                        String text = validator.validateAndDecode(content.toByteArray(), path);
                        String language = validator.detectLanguage(path);
                        accepted.add(new SourceFile(
                                path,
                                leaf,
                                language,
                                text,
                                fileBytes,
                                validator.countLines(text)));
                    } catch (IllegalArgumentException ignored) {
                        // Unsupported text encodings and binary content are filtered from source submissions.
                    }
                    if (accepted.size() > maximumAcceptedFiles) {
                        throw new IllegalArgumentException("ZIP archive contains too many accepted source files");
                    }
                }
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("ZIP archive is invalid or could not be read");
        }

        if (accepted.isEmpty()) {
            throw new IllegalArgumentException("ZIP archive contains no supported source files");
        }
        return List.copyOf(accepted);
    }
}



