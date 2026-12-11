package com.aiinterview.backend.repository;

import com.aiinterview.backend.entity.HumanRating;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface HumanRatingRepository extends JpaRepository<HumanRating, Long> {
    Optional<HumanRating> findByQuestionIdAndRaterId(Long questionId, Long raterId);
    void deleteByQuestionIdIn(java.util.Collection<Long> ids);
    void deleteByRaterId(Long raterId);
    java.util.List<HumanRating> findByQuestionIdInOrRaterId(java.util.Collection<Long> ids, Long raterId);
}
