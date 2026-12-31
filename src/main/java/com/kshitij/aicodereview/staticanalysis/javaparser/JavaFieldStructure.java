package com.kshitij.aicodereview.staticanalysis.javaparser;

import java.util.List;

public record JavaFieldStructure(
        String file,
        String declaringType,
        String name,
        String type,
        List<String> modifiers,
        Integer lineNumber,
        Integer endLineNumber) {

    public JavaFieldStructure {
        modifiers = List.copyOf(modifiers);
    }
}

