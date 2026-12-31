package com.kshitij.aicodereview.review.repository;

import com.kshitij.aicodereview.review.entity.Review;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Locale;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, UUID>, JpaSpecificationExecutor<Review> {

	Optional<Review> findByIdAndUser_Id(UUID reviewId, UUID userId);

	default Page<Review> searchOwned(
			@Param("userId") UUID userId,
			@Param("title") String title,
			@Param("status") Review.Status status,
			@Param("createdAfter") Instant createdAfter,
			@Param("createdBefore") Instant createdBefore,
			Pageable pageable) {
		Specification<Review> specification = (root, query, builder) -> {
			var predicates = new ArrayList<Predicate>();
			predicates.add(builder.equal(root.get("user").get("id"), userId));
			if (title != null) {
				String escapedTitle = title.toLowerCase(Locale.ROOT)
						.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
				predicates.add(builder.like(builder.lower(root.get("title")),
						"%" + escapedTitle + "%", '\\'));
			}
			if (status != null) {
				predicates.add(builder.equal(root.get("status"), status));
			}
			if (createdAfter != null) {
				predicates.add(builder.greaterThanOrEqualTo(root.get("createdAt"), createdAfter));
			}
			if (createdBefore != null) {
				predicates.add(builder.lessThanOrEqualTo(root.get("createdAt"), createdBefore));
			}
			return builder.and(predicates.toArray(Predicate[]::new));
		};
		return findAll(specification, pageable);
	}

	List<Review> findAllByStatus(Review.Status status);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select review from Review review where review.id = :reviewId")
	Optional<Review> findByIdForUpdate(@Param("reviewId") UUID reviewId);
}

