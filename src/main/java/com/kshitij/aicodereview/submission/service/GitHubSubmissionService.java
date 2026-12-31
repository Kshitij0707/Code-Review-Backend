package com.kshitij.aicodereview.submission.service;

import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.github.service.GitHubRepositorySourceProvider;
import com.kshitij.aicodereview.submission.dto.CreateReviewResponse;
import com.kshitij.aicodereview.submission.dto.GitHubRepositoryRequest;
import org.springframework.stereotype.Service;

@Service
public class GitHubSubmissionService {

    private final GitHubRepositorySourceProvider sourceProvider;
    private final SubmissionService submissionService;

    public GitHubSubmissionService(
            GitHubRepositorySourceProvider sourceProvider, SubmissionService submissionService) {
        this.sourceProvider = sourceProvider;
        this.submissionService = submissionService;
    }

    public CreateReviewResponse submit(AuthenticatedUser principal, GitHubRepositoryRequest request) {
        var repository = sourceProvider.parseRepositoryUrl(request.repositoryUrl());
        return submissionService.submitGitHubRepository(principal, request.title(), repository);
    }
}


