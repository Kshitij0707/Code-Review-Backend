package com.kshitij.aicodereview.ai.review.provider;

import com.kshitij.aicodereview.ai.review.model.CodeReviewResult;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisFinding;
import java.util.List;

public interface CodeReviewProvider {

    CodeReviewResult review(List<SourceFile> sourceFiles, List<AnalysisFinding> issues);
}
