package com.kshitij.aicodereview.fileprocessing.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.fileprocessing.validation.SourceFileValidator;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

class ZipSourceProcessorTests {

    @Test
    void acceptsSupportedTextAndFiltersUnsupportedAndGeneratedFiles() throws IOException {
        ZipSourceProcessor processor = processor(1000, 1000, 2000, 10, 10);
        MultipartFile archive = zip(
                entry("project/src/Main.java", "class Main {}\n"),
                entry("project/README.md", "documentation"),
                entry("project/node_modules/dependency.js", "ignored"));

        List<SourceFile> accepted = processor.process(archive);

        assertEquals(1, accepted.size());
        assertEquals("project/src/Main.java", accepted.getFirst().relativePath());
        assertEquals("Main.java", accepted.getFirst().originalFilename());
        assertEquals("JAVA", accepted.getFirst().language());
        assertEquals("class Main {}\n", accepted.getFirst().content());
    }

    @Test
    void rejectsPathTraversalInFileAndDirectoryEntries() {
        ZipSourceProcessor processor = processor(1000, 1000, 2000, 10, 10);

        assertThrows(IllegalArgumentException.class,
                () -> processor.process(zip(entry("../escape.java", "class Escape {}"))));
        assertThrows(IllegalArgumentException.class,
                () -> processor.process(zip(entry("../", ""))));
    }

    @Test
    void enforcesIndividualAndTotalExpandedSizeLimits() {
        ZipSourceProcessor individualLimit = processor(1000, 5, 100, 10, 10);
        assertThrows(IllegalArgumentException.class,
                () -> individualLimit.process(zip(entry("Large.java", "123456"))));

        ZipSourceProcessor totalLimit = processor(1000, 10, 5, 10, 10);
        assertThrows(IllegalArgumentException.class,
                () -> totalLimit.process(zip(entry("One.java", "123"), entry("Two.java", "456"))));
    }

    @Test
    void enforcesArchiveAcceptedFileAndEntryLimits() {
        assertThrows(IllegalArgumentException.class,
                () -> processor(10, 100, 1000, 10, 10).process(zip(entry("A.java", "class A {}"))));
        assertThrows(IllegalArgumentException.class,
                () -> processor(1000, 100, 1000, 1, 10).process(
                        zip(entry("A.java", "class A {}"), entry("B.java", "class B {}"))));
        assertThrows(IllegalArgumentException.class,
                () -> processor(1000, 100, 1000, 10, 1).process(
                        zip(entry("A.java", "class A {}"), entry("notes.txt", "ignored"))));
    }

    @Test
    void rejectsMalformedArchivesAndArchivesWithoutSupportedSources() {
        ZipSourceProcessor processor = processor(1000, 100, 1000, 10, 10);
        MultipartFile malformed = new MockMultipartFile(
                "file", "project.zip", "application/zip", "not a zip".getBytes(StandardCharsets.UTF_8));

        assertThrows(IllegalArgumentException.class, () -> processor.process(malformed));
        assertThrows(IllegalArgumentException.class,
                () -> processor.process(zipUnchecked(entry("README.md", "docs"))));
    }

    private ZipSourceProcessor processor(
            long archiveLimit, long fileLimit, long totalLimit, int fileCountLimit, int entryLimit) {
        SourceFileValidator validator = new SourceFileValidator(fileLimit);
        return new ZipSourceProcessor(validator, archiveLimit, fileLimit, totalLimit, fileCountLimit, entryLimit);
    }

    private Entry entry(String path, String content) {
        return new Entry(path, content.getBytes(StandardCharsets.UTF_8));
    }

    private MultipartFile zip(Entry... entries) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream output = new ZipOutputStream(bytes)) {
            for (Entry entry : entries) {
                output.putNextEntry(new ZipEntry(entry.path()));
                output.write(entry.content());
                output.closeEntry();
            }
        }
        return new MockMultipartFile("file", "project.zip", "application/zip", bytes.toByteArray());
    }

    private MultipartFile zipUnchecked(Entry... entries) {
        try {
            return zip(entries);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private record Entry(String path, byte[] content) {
    }
}


