package com.aiinterview.backend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Data
@NoArgsConstructor
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"question_id", "rater_id"}))
public class HumanRating {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "question_id", nullable = false)
    private Long questionId;
    @Column(name = "rater_id", nullable = false)
    private Long raterId;
    private String raterName;
    private double relevance;
    private double technicalDepth;
    private double structure;
    private double clarity;

    public double[] scores() {
        return new double[]{relevance, technicalDepth, structure, clarity};
    }
}
