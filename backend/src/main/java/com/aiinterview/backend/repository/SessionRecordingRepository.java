package com.aiinterview.backend.repository;

import com.aiinterview.backend.entity.SessionRecording;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.*;

public interface SessionRecordingRepository extends JpaRepository<SessionRecording, UUID> {
    interface Summary {
        UUID getId();
        Long getInterviewId();
        Instant getCreatedAt();
        String getMimeType();
    }

    List<Summary> findByOwnerIdAndInterviewIdOrderByCreatedAtAsc(Long ownerId, Long interviewId);
    List<Summary> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);
    Optional<SessionRecording> findByIdAndOwnerId(UUID id, Long ownerId);
    List<SessionRecording> findByOwnerId(Long ownerId);
    @Modifying
    @Query("delete from SessionRecording r where r.ownerId = :ownerId")
    void deleteByOwnerId(@org.springframework.data.repository.query.Param("ownerId") Long ownerId);
}
