package com.aiinterview.backend.repository;

import com.aiinterview.backend.entity.InterviewRecording;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface InterviewRecordingRepository extends JpaRepository<InterviewRecording, Long> {
    List<InterviewRecording> findByOwnerId(Long ownerId);
    void deleteByOwnerId(Long ownerId);
}
