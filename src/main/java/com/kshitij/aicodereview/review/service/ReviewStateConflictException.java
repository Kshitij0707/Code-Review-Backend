package com.kshitij.aicodereview.review.service;

public class ReviewStateConflictException extends RuntimeException {

    public ReviewStateConflictException(String message) {
        super(message);
    }
}

