package com.kshitij.aicodereview.documentation.model;

import java.util.List;

public record DocumentationBundle(List<DocumentationItem> documents) {

    public DocumentationBundle {
        documents = List.copyOf(documents);
    }
}

