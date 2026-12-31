package com.kshitij.aicodereview.review.repository;

import com.kshitij.aicodereview.review.entity.ReviewIssue;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewIssueRepository extends JpaRepository<ReviewIssue, UUID> {

    List<ReviewIssue> findAllByReview_IdOrderBySeverityAscIdAsc(UUID reviewId);

    @Modifying
    @Query("delete from ReviewIssue issue where issue.review.id = :reviewId")
    void deleteAllForReview(@Param("reviewId") UUID reviewId);
}

