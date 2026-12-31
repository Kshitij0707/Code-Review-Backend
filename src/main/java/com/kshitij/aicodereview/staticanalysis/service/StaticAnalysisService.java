package com.kshitij.aicodereview.staticanalysis.service;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.checkstyle.CheckstyleAnalyzer;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import com.kshitij.aicodereview.staticanalysis.model.StaticAnalysisResult;
import com.kshitij.aicodereview.staticanalysis.javaparser.JavaParserAnalyzer;
import com.kshitij.aicodereview.staticanalysis.javaparser.JavaStructureResult;
import com.kshitij.aicodereview.staticanalysis.pmd.PmdAnalyzer;
import com.kshitij.aicodereview.staticanalysis.spotbugs.SpotBugsAnalyzer;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class StaticAnalysisService {

    private final CheckstyleAnalyzer checkstyleAnalyzer;
    private final PmdAnalyzer pmdAnalyzer;
    private final SpotBugsAnalyzer spotBugsAnalyzer;
    private final JavaParserAnalyzer javaParserAnalyzer;

    public StaticAnalysisService(
            CheckstyleAnalyzer checkstyleAnalyzer,
            PmdAnalyzer pmdAnalyzer,
            SpotBugsAnalyzer spotBugsAnalyzer,
            JavaParserAnalyzer javaParserAnalyzer) {
        this.checkstyleAnalyzer = checkstyleAnalyzer;
        this.pmdAnalyzer = pmdAnalyzer;
        this.spotBugsAnalyzer = spotBugsAnalyzer;
        this.javaParserAnalyzer = javaParserAnalyzer;
    }

    public StaticAnalysisResult analyze(List<SourceFile> sourceFiles) {
        List<SourceFile> files = sourceFiles == null ? List.of() : List.copyOf(sourceFiles);
        JavaStructureResult javaStructure = runJavaParserSafely(files);
        return new StaticAnalysisResult(List.of(
                runSafely("CHECKSTYLE", () -> checkstyleAnalyzer.analyze(files)),
                runSafely("PMD", () -> pmdAnalyzer.analyze(files)),
                runSafely("SPOTBUGS", () -> spotBugsAnalyzer.analyze(files)),
                javaStructure.engine()), javaStructure);
    }

    private JavaStructureResult runJavaParserSafely(List<SourceFile> files) {
        try {
            return javaParserAnalyzer.analyze(files);
        } catch (RuntimeException exception) {
            return new JavaStructureResult(
                    new AnalysisEngineResult("JAVAPARSER", AnalysisEngineResult.Status.FAILED,
                            List.of(), "JavaParser analysis failed"),
                    List.of(), List.of(), List.of(), List.of(), List.of());
        }
    }

    private AnalysisEngineResult runSafely(String engine, EngineExecution execution) {
        try {
            return execution.run();
        } catch (RuntimeException exception) {
            return new AnalysisEngineResult(engine, AnalysisEngineResult.Status.FAILED,
                    List.of(), engine + " analysis failed");
        }
    }

    @FunctionalInterface
    private interface EngineExecution {
        AnalysisEngineResult run();
    }
}

