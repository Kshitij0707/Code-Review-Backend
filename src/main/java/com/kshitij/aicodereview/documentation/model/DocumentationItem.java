package com.kshitij.aicodereview.documentation.model;

public record DocumentationItem(
        DocumentationScope scope,
        String file,
        String symbol,
        String format,
        String content) {
}

