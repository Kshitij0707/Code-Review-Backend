package com.kshitij.aicodereview.staticanalysis.spotbugs;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class SpotBugsAnalyzer {

    public AnalysisEngineResult analyze(List<SourceFile> sourceFiles) {
        boolean hasJavaSource = sourceFiles != null && sourceFiles.stream()
                .filter(Objects::nonNull)
                .anyMatch(file -> "JAVA".equalsIgnoreCase(file.language()));
        if (!hasJavaSource) {
            return new AnalysisEngineResult("SPOTBUGS", AnalysisEngineResult.Status.SKIPPED,
                    List.of(), "No Java source files were submitted");
        }
        return new AnalysisEngineResult("SPOTBUGS", AnalysisEngineResult.Status.SKIPPED,
                List.of(), "SpotBugs requires trusted compiled bytecode; no safe bytecode is available");
    }
}


