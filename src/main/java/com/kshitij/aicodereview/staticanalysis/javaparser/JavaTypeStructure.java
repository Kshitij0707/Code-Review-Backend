package com.kshitij.aicodereview.staticanalysis.javaparser;

public record JavaTypeStructure(
        String file,
        String name,
        String kind,
        String qualifiedName,
        String parentType,
        Integer lineNumber,
        Integer endLineNumber) {
}

