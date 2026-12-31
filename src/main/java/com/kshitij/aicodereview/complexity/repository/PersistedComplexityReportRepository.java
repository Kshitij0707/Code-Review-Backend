package com.kshitij.aicodereview.complexity.repository;

import com.kshitij.aicodereview.complexity.entity.PersistedComplexityReport;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PersistedComplexityReportRepository extends JpaRepository<PersistedComplexityReport, UUID> {

    Optional<PersistedComplexityReport> findByReview_Id(UUID reviewId);

    @Modifying
    @Query("delete from PersistedComplexityReport report where report.review.id = :reviewId")
    void deleteAllForReview(@Param("reviewId") UUID reviewId);
}

