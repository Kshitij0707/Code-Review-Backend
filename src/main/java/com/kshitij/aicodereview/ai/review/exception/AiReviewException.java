package com.kshitij.aicodereview.ai.review.exception;

import org.springframework.http.HttpStatus;

public class AiReviewException extends RuntimeException {

    private final HttpStatus status;

    public AiReviewException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public AiReviewException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
