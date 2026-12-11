package com.aiinterview.backend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Data
@NoArgsConstructor
public class InterviewRecording {
    @Id
    private Long questionId;
    @Column(nullable = false)
    private Long ownerId;
    @Column(nullable = false)
    private String mimeType;
    @Lob
    @Column(nullable = false)
    private byte[] contents;
}
