package com.kshitij.aicodereview.documentation.provider;

import com.kshitij.aicodereview.documentation.model.DocumentationBundle;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.javaparser.JavaStructureResult;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding;
import java.util.List;

public interface DocumentationProvider {

    DocumentationBundle generate(
            List<SourceFile> sourceFiles,
            JavaStructureResult javaStructure,
            List<AnalysisFinding> analysisContext);
}

