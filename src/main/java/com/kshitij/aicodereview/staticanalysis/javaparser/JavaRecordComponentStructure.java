package com.kshitij.aicodereview.staticanalysis.javaparser;

public record JavaRecordComponentStructure(
        String file,
        String declaringType,
        String name,
        String type,
        Integer lineNumber,
        Integer endLineNumber) {
}

