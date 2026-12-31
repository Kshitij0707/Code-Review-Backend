package com.kshitij.aicodereview.staticanalysis.javaparser;

public record ParseError(
        String file,
        Integer lineNumber,
        String description) {
}

