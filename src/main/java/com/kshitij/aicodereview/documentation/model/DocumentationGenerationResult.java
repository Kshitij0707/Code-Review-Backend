package com.kshitij.aicodereview.documentation.model;

import java.util.List;

public record DocumentationGenerationResult(List<DocumentationItem> documents) {

    public DocumentationGenerationResult {
        documents = List.copyOf(documents);
    }
}

