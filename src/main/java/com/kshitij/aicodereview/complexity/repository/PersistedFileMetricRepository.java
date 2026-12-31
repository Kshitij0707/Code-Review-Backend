package com.kshitij.aicodereview.complexity.repository;

import com.kshitij.aicodereview.complexity.entity.PersistedFileMetric;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PersistedFileMetricRepository extends JpaRepository<PersistedFileMetric, UUID> {

    List<PersistedFileMetric> findAllByReviewFile_Review_Id(UUID reviewId);

    @Modifying
    @Query("delete from PersistedFileMetric metric where metric.reviewFile.review.id = :reviewId")
    void deleteAllForReview(@Param("reviewId") UUID reviewId);
}

