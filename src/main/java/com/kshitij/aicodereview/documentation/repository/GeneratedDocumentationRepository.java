package com.kshitij.aicodereview.documentation.repository;

import com.kshitij.aicodereview.documentation.entity.GeneratedDocumentation;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GeneratedDocumentationRepository extends JpaRepository<GeneratedDocumentation, UUID> {

    List<GeneratedDocumentation> findAllByReview_IdOrderByCreatedAtAsc(UUID reviewId);

    @Modifying
    @Query("delete from GeneratedDocumentation document where document.review.id = :reviewId")
    void deleteAllForReview(@Param("reviewId") UUID reviewId);
}

