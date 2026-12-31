package com.kshitij.aicodereview.github.model;

import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import java.util.List;

public record GitHubRepositorySources(
        String repositoryUrl,
        String owner,
        String repository,
        String defaultBranch,
        List<SourceFile> files) {

    public GitHubRepositorySources {
        files = List.copyOf(files);
    }
}

