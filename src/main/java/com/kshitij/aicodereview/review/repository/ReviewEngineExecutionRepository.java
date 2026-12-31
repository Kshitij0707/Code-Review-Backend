package com.kshitij.aicodereview.review.repository;

import com.kshitij.aicodereview.review.entity.ReviewEngineExecution;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewEngineExecutionRepository extends JpaRepository<ReviewEngineExecution, UUID> {

    List<ReviewEngineExecution> findAllByReview_IdOrderByStartedAtAsc(UUID reviewId);

    @Modifying
    @Query("delete from ReviewEngineExecution execution where execution.review.id = :reviewId")
    void deleteAllForReview(@Param("reviewId") UUID reviewId);
}

