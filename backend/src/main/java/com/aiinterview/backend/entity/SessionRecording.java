package com.aiinterview.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class SessionRecording {
    @Id private UUID id;
    @Column(nullable = false) private Long ownerId;
    @Column(nullable = false) private Long interviewId;
    @Column(nullable = false) private Instant createdAt;
    @Column(nullable = false) private String mimeType;
    @Column(nullable = false, length = 8000000) private byte[] contents;
}
