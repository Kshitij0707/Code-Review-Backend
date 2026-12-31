package com.kshitij.aicodereview.documentation.exception;

import org.springframework.http.HttpStatus;

public class DocumentationGenerationException extends RuntimeException {

    private final HttpStatus status;

    public DocumentationGenerationException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public DocumentationGenerationException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}

