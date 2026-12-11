package com.aiinterview.backend.repository;

import com.aiinterview.backend.entity.Interview;
import com.aiinterview.backend.entity.InterviewQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InterviewQuestionRepository extends JpaRepository<InterviewQuestion, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select q from InterviewQuestion q where q.id = :id")
    java.util.Optional<InterviewQuestion> lockById(@org.springframework.data.repository.query.Param("id") Long id);
    List<InterviewQuestion> findByInterviewOrderByDisplayOrderAsc(Interview interview);
}
