package com.aiinterview.backend.repository;

import com.aiinterview.backend.entity.Interview;
import com.aiinterview.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InterviewRepository extends JpaRepository<Interview, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select i from Interview i where i.id = :id")
    java.util.Optional<Interview> lockById(@org.springframework.data.repository.query.Param("id") Long id);
    java.util.Optional<Interview> findByShareDigest(String shareDigest);
    List<Interview> findByUserOrderByCreatedAtDesc(User user);
}
