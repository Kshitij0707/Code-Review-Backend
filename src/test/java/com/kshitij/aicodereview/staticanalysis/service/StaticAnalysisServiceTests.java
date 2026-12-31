package com.kshitij.aicodereview.staticanalysis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.staticanalysis.checkstyle.CheckstyleAnalyzer;
import com.kshitij.aicodereview.staticanalysis.javaparser.JavaParserAnalyzer;
import com.kshitij.aicodereview.staticanalysis.javaparser.JavaStructureResult;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import com.kshitij.aicodereview.staticanalysis.pmd.PmdAnalyzer;
import com.kshitij.aicodereview.staticanalysis.spotbugs.SpotBugsAnalyzer;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StaticAnalysisServiceTests {

    @Mock
    private CheckstyleAnalyzer checkstyleAnalyzer;
    @Mock
    private PmdAnalyzer pmdAnalyzer;
    @Mock
    private SpotBugsAnalyzer spotBugsAnalyzer;
    @Mock
    private JavaParserAnalyzer javaParserAnalyzer;
    @InjectMocks
    private StaticAnalysisService staticAnalysisService;

    @Test
    void recordsEngineFailuresIndependently() {
        when(checkstyleAnalyzer.analyze(List.of())).thenReturn(
                new AnalysisEngineResult("CHECKSTYLE", AnalysisEngineResult.Status.SUCCEEDED, List.of(), null));
        when(pmdAnalyzer.analyze(List.of())).thenThrow(new IllegalStateException("test failure"));
        when(spotBugsAnalyzer.analyze(List.of())).thenReturn(
                new AnalysisEngineResult("SPOTBUGS", AnalysisEngineResult.Status.SKIPPED, List.of(), "not available"));
        when(javaParserAnalyzer.analyze(List.of())).thenReturn(new JavaStructureResult(
                new AnalysisEngineResult("JAVAPARSER", AnalysisEngineResult.Status.SUCCEEDED, List.of(), null),
                List.of(), List.of(), List.of(), List.of(), List.of()));

        var result = staticAnalysisService.analyze(List.of());

        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.engines().get(0).status());
        assertEquals(AnalysisEngineResult.Status.FAILED, result.engines().get(1).status());
        assertEquals(AnalysisEngineResult.Status.SKIPPED, result.engines().get(2).status());
        assertEquals(AnalysisEngineResult.Status.SUCCEEDED, result.engines().get(3).status());
        assertEquals(4, result.engines().size());
        assertTrue(result.javaStructure().types().isEmpty());
    }
}

