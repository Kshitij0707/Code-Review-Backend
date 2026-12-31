package com.kshitij.aicodereview.review.service;

public class ReviewNotFoundException extends RuntimeException {

    public ReviewNotFoundException() {
        super("Review was not found");
    }
}

