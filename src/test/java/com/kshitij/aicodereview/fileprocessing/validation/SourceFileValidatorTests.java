package com.kshitij.aicodereview.fileprocessing.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SourceFileValidatorTests {

    private final SourceFileValidator validator = new SourceFileValidator(2097152);

    @Test
    void detectsSupportedLanguage() {
        assertEquals("JAVA", validator.detectLanguage("src/Main.java"));
        assertEquals("TYPESCRIPT", validator.detectLanguage("component.tsx"));
    }

    @Test
    void rejectsUnsupportedExtension() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateFilename("image.png"));
    }

    @Test
    void rejectsTraversalAndGeneratedDirectories() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateFilename("../Main.java"));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateFilename("node_modules/app.js"));
    }

    @Test
    void rejectsBinaryUtf8Content() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateAndDecode(new byte[]{0, 1, 2}, "file.java"));
    }

    @Test
    void countsPhysicalLinesIncludingWhitespaceAndExcludingTrailingPhantomLine() {
        assertEquals(0, validator.countLines(""));
        assertEquals(1, validator.countLines(" \t"));
        assertEquals(2, validator.countLines("first\n\n"));
        assertEquals(2, validator.countLines("first\r\nsecond"));
        assertEquals(2, validator.countLines("first\nsecond\n"));
    }
}

