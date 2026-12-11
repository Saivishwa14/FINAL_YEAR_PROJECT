package com.aiinterview.backend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Data
@NoArgsConstructor
public class LatencySample {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String operation;
    private String source;
    private long elapsedMs;
    private boolean successful;
}
