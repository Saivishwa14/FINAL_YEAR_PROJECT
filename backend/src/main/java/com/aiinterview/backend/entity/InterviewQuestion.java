package com.aiinterview.backend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "interview_questions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interview_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Interview interview;

    @Column(name = "question_text", nullable = false, length = 1000)
    private String questionText;

    @Column(name = "sample_answer", length = 2000)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String sampleAnswer;

    @Column(length = 1000)
    private String exampleInput;

    @Column(length = 1000)
    private String exampleOutput;

    @Column(name = "candidate_answer", length = 20000)
    private String candidateAnswer;

    @Column(length = 20)
    private String codingLanguage;

    @Column(name = "score")
    private Double score;

    @Column(name = "confidence_score")
    private Double confidenceScore;

    @Column(name = "eye_contact_score")
    private Double eyeContactScore;

    @Column(name = "evaluation_feedback", columnDefinition = "TEXT")
    private String evaluationFeedback;

    @Column(length = 14000)
    private String rubricJson;

    @Column(length = 2000)
    private String starJson;

    private Boolean fallbackUsed;

    private Long evaluationLatencyMs;
    private Long generationLatencyMs;
    private Boolean generationFallback;
    private String difficulty;
    @Column(length = 2000)
    private String speechJson;
    @Column(length = 7000)
    private String rewriteJson;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;
}
