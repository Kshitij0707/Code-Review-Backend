package com.kshitij.aicodereview.staticanalysis.javaparser;

import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.util.List;

public record JavaStructureResult(
        AnalysisEngineResult engine,
        List<JavaTypeStructure> types,
        List<JavaCallableStructure> callables,
        List<JavaFieldStructure> fields,
        List<JavaRecordComponentStructure> recordComponents,
        List<ParseError> parseErrors) {

    public JavaStructureResult {
        types = List.copyOf(types);
        callables = List.copyOf(callables);
        fields = List.copyOf(fields);
        recordComponents = List.copyOf(recordComponents);
        parseErrors = List.copyOf(parseErrors);
    }
}

