package com.kshitij.aicodereview.review.repository;

import com.kshitij.aicodereview.review.entity.ReviewFile;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewFileRepository extends JpaRepository<ReviewFile, UUID> {

	List<ReviewFile> findAllByReview_Id(UUID reviewId);

	@Modifying
	@Query("delete from ReviewFile file where file.review.id = :reviewId")
	void deleteAllForReview(@Param("reviewId") UUID reviewId);
}

