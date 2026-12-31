package com.kshitij.aicodereview.fileprocessing.validation;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SourceFileValidator {

    private static final Set<String> GENERATED_DIRECTORIES = Set.of(
            "node_modules", "target", "build", "dist", ".git", ".gradle",
            "__pycache__", "vendor");

    private static final Map<String, String> EXTENSION_LANGUAGES = Map.ofEntries(
            Map.entry("java", "JAVA"), Map.entry("py", "PYTHON"),
            Map.entry("js", "JAVASCRIPT"), Map.entry("jsx", "JAVASCRIPT"),
            Map.entry("ts", "TYPESCRIPT"), Map.entry("tsx", "TYPESCRIPT"),
            Map.entry("c", "C"), Map.entry("h", "C"),
            Map.entry("cpp", "CPP"), Map.entry("hpp", "CPP"),
            Map.entry("cc", "CPP"), Map.entry("hh", "CPP"),
            Map.entry("cs", "C_SHARP"), Map.entry("go", "GO"),
            Map.entry("kt", "KOTLIN"), Map.entry("kts", "KOTLIN"),
            Map.entry("php", "PHP"), Map.entry("rb", "RUBY"),
            Map.entry("rs", "RUST"), Map.entry("swift", "SWIFT"),
            Map.entry("sql", "SQL"), Map.entry("html", "HTML"),
            Map.entry("css", "CSS"), Map.entry("sh", "SHELL"));

    private final long maximumIndividualFileSize;

    public SourceFileValidator(
            @Value("${app.submission.max-individual-file:2097152}") long maximumIndividualFileSize) {
        this.maximumIndividualFileSize = maximumIndividualFileSize;
    }

    public String validateFilename(String suppliedFilename) {
        String filename = validateRelativePath(suppliedFilename);

        String leaf = filename.substring(filename.lastIndexOf('/') + 1);
        if (isGeneratedPath(filename)) {
            throw new IllegalArgumentException("Generated or dependency directory is not allowed");
        }
        if (leaf.isBlank() || leaf.length() > 255) {
            throw new IllegalArgumentException("Invalid source filename");
        }
        if (!isAllowedExtension(leaf)) {
            throw new IllegalArgumentException("Unsupported source file extension: " + leaf);
        }
        return filename;
    }

    public String validateRelativePath(String suppliedPath) {
        if (suppliedPath == null || suppliedPath.isBlank()) {
            throw new IllegalArgumentException("Relative path is required");
        }

        String filename = suppliedPath.replace('\\', '/');
        try {
            Path path = Path.of(filename);
            if (path.isAbsolute() || filename.contains("..") || filename.contains(":")) {
                throw new IllegalArgumentException("Invalid relative path");
            }
        } catch (InvalidPathException exception) {
            throw new IllegalArgumentException("Invalid relative path");
        }

        return filename;
    }

    public boolean isGeneratedPath(String filename) {
        for (String directory : filename.split("/")) {
            if (GENERATED_DIRECTORIES.contains(directory.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public String validateAndDecode(byte[] bytes, String suppliedFilename) {
        if (bytes.length == 0) {
            throw new IllegalArgumentException("Source file must not be empty");
        }
        if (bytes.length > maximumIndividualFileSize) {
            throw new IllegalArgumentException("Source file exceeds the 2 MB size limit");
        }

        validateFilename(suppliedFilename);
        try {
            String content = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
            for (int index = 0; index < content.length(); index++) {
                char character = content.charAt(index);
                if (character == '\0' || (Character.isISOControl(character)
                        && character != '\n' && character != '\r' && character != '\t')) {
                    throw new IllegalArgumentException("Source file must contain text, not binary content");
                }
            }
            return content;
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException("Source file must contain valid UTF-8 text");
        }
    }

    public String detectLanguage(String filename) {
        String leaf = filename.substring(filename.lastIndexOf('/') + 1);
        int separator = leaf.lastIndexOf('.');
        if (separator < 0) {
            throw new IllegalArgumentException("Source file has no extension");
        }
        String extension = leaf.substring(separator + 1).toLowerCase(Locale.ROOT);
        return EXTENSION_LANGUAGES.get(extension);
    }

    public boolean isAllowedExtension(String filename) {
        int separator = filename.lastIndexOf('.');
        if (separator < 0) {
            return false;
        }
        return EXTENSION_LANGUAGES.containsKey(filename.substring(separator + 1).toLowerCase(Locale.ROOT));
    }

    public int countLines(String content) {
        if (content.isEmpty()) {
            return 0;
        }
        int lines = 1;
        for (int index = 0; index < content.length(); index++) {
            if (content.charAt(index) == '\n') {
                lines++;
            }
        }
        return lines;
    }
}
