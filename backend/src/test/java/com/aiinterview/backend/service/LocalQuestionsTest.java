package com.aiinterview.backend.service;

import org.junit.jupiter.api.Test;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class LocalQuestionsTest {
    @Test
    void technicalFallbackHasWorkedAnswerWithoutProvider() {
        var technical = TechnicalReferences.exercise("PostgreSQL", 1, "medium");
        assertTrue(technical.question().contains("LEFT JOIN"));
        assertTrue(technical.answer().contains("NULL"));
    }
    @Test
    void runnableExercisesHaveInputOutputAndReferenceCode() {
        for (int order = 1; order <= 5; order++) {
            var exercise = LocalQuestions.codingExercise(42, order, "medium");
            assertFalse(exercise.input().isBlank());
            assertFalse(exercise.output().isBlank());
            assertTrue(exercise.answer().contains("console.log"));
            assertFalse(LocalQuestions.aptitudeAnswer(42, order).isBlank());
        }
    }
    @Test
    void fixedBehavioralQuestionsUseTheirPosition() {
        assertEquals("Tell me about yourself and your academic background.", LocalQuestions.behavioral(1));
        assertEquals("Where do you see yourself in five years?", LocalQuestions.behavioral(5));
        assertEquals(5, IntStream.rangeClosed(1, 5).mapToObj(LocalQuestions::behavioral).distinct().count());
    }

    @Test
    void codingAndAptitudeInputsVaryAcrossSessions() {
        for (String type : new String[]{"CODING", "APTITUDE"}) {
            assertTrue(IntStream.rangeClosed(1, 20)
                    .mapToObj(id -> LocalQuestions.generate(type, "General", id, 1, "medium", null)).distinct().count() > 1);
        }
    }

    @Test
    void technicalQuestionsUseRoleSkillsAndPreviousAnswer() {
        String question = LocalQuestions.generate("TECHNICAL", "SQL", 1, 2, "hard", "I would add an index.");
        assertTrue(question.contains("SQL"));
        assertTrue(question.contains("add an index"));
        assertTrue(question.contains("trade-offs"));
        assertTrue(LocalQuestions.generate("GAPS", "Docker", 1, 3, "easy", null).contains("Docker"));
    }
}
