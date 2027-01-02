package com.kshitij.aicodereview.fileprocessing.model;

public record SourceFile(
        String relativePath,
        String originalFilename,
        String language,
        String content,
        long fileSize,
        int lineCount) {

    public SourceFile {
        lineCount = countPhysicalLines(content);
    }

    public static int countPhysicalLines(String content) {
        if (content == null || content.isEmpty()) {
            return 0;
        }

        int lines = 0;
        boolean endsWithLineTerminator = false;
        for (int index = 0; index < content.length(); index++) {
            char character = content.charAt(index);
            if (character == '\r') {
                lines++;
                if (index + 1 < content.length() && content.charAt(index + 1) == '\n') {
                    index++;
                }
                endsWithLineTerminator = true;
            } else if (character == '\n' || character == '\u000B' || character == '\u000C'
                    || character == '\u0085' || character == '\u2028' || character == '\u2029') {
                lines++;
                endsWithLineTerminator = true;
            } else {
                endsWithLineTerminator = false;
            }
        }
        return lines + (endsWithLineTerminator ? 0 : 1);
    }
}

