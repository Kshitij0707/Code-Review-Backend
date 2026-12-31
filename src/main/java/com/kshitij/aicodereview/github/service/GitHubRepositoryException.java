package com.kshitij.aicodereview.github.service;

import org.springframework.http.HttpStatus;

public class GitHubRepositoryException extends RuntimeException {

    private final HttpStatus status;

    public GitHubRepositoryException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public GitHubRepositoryException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}

