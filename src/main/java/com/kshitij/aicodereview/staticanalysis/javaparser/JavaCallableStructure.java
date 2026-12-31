package com.kshitij.aicodereview.staticanalysis.javaparser;

public record JavaCallableStructure(
        String file,
        String declaringType,
        String name,
        String signature,
        Kind kind,
        Integer lineNumber,
        Integer endLineNumber) {

    public enum Kind {
        METHOD,
        CONSTRUCTOR
    }
}

