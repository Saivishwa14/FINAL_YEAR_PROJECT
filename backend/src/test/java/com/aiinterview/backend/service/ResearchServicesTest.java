package com.aiinterview.backend.service;

import com.aiinterview.backend.entity.*;
import com.aiinterview.backend.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ResearchServicesTest {
    private final ScoringRubric rubric = new ScoringRubric(new double[]{0.35, 0.30, 0.20, 0.15});
    private final LatencyService latency = new LatencyService(mock(LatencySampleRepository.class));

    @Test
    void rubricUsesConfiguredWeightsAndRejectsInvalidScores() throws Exception {
        var json = new ObjectMapper().readTree("""
                {"criteria":[{"name":"relevance","score":10,"reason":"Direct"},
                {"name":"technical depth","score":8,"reason":"Detailed"},
                {"name":"structure","score":6,"reason":"Ordered"},
                {"name":"clarity","score":4,"reason":"Some jargon"}],
                "strengths":[],"weaknesses":[],"overall":2}
                """);
        assertEquals(7.7, rubric.parse(json).overall(), 1e-9);
        ((com.fasterxml.jackson.databind.node.ObjectNode) json.get("criteria").get(0)).put("score", 11);
        assertThrows(IllegalArgumentException.class, () -> rubric.parse(json));
        assertThrows(IllegalArgumentException.class, () -> new ScoringRubric(new double[]{1, 1, 1, 1}));
    }

    @Test
    void fallbackIsDeterministicAndBlankAnswersScoreZero() {
        var result = rubric.fallback("Describe database indexing", "Database indexing reduces scan cost.", "database");
        assertEquals(result, rubric.fallback("Describe database indexing", "Database indexing reduces scan cost.", "database"));
        assertEquals(0, rubric.fallback("Describe indexing", "", "").overall());
        assertTrue(result.criteria().getFirst().score() > rubric.fallback("Describe database indexing", "I like drawing.", "").criteria().getFirst().score());
    }

    @Test
    void agreementHandlesTiesAndUndefinedStatistics() {
        var service = new ValidationStatistics();
        var perfect = service.compare(new double[]{2, 5, 5, 9}, new double[]{2, 5, 5, 9});
        assertEquals(1, perfect.pearson(), 1e-9);
        assertEquals(1, perfect.spearman(), 1e-9);
        assertEquals(1, perfect.kappa(), 1e-9);
        assertEquals(0, perfect.meanAbsoluteError(), 1e-9);
        var one = service.compare(new double[]{3}, new double[]{3});
        assertNull(one.pearson());
        assertNull(one.kappa());
        assertEquals(0, service.compare(new double[0], new double[0]).n());
    }

    @Test
    void starFallbackDetectsEvidenceAndListsMissingParts() {
        var service = new BehavioralFeedback(mock(GeminiService.class), latency);
        var result = service.fallback("During a migration, I had to fix outages. I implemented a retry policy. As a result, downtime fell.");
        assertTrue(result.situation() && result.task() && result.action() && result.result());
        var partial = service.fallback("I implemented a retry policy.");
        assertFalse(partial.result());
        assertTrue(partial.suggestion().contains("give the outcome"));
    }

    @Test
    void difficultyMovesOneLevelAndClampsAtEnds() {
        assertEquals("hard", InterviewService.nextDifficulty("medium", 7));
        assertEquals("easy", InterviewService.nextDifficulty("medium", 4));
        assertEquals("easy", InterviewService.nextDifficulty("easy", 0));
        assertEquals("hard", InterviewService.nextDifficulty("hard", 10));
        assertEquals("medium", InterviewService.nextDifficulty("medium", 6.9));
    }

    @Test
    void rewriteFallbackReturnsChecklistWithoutInventingAnAnswer() {
        var result = new AnswerRewrite(mock(GeminiService.class), latency).suggest("Explain caching", "I do not know.");
        assertTrue(result.checklist());
        assertTrue(result.text().contains("hypothetical"));
    }

    @Test
    void fairnessFallbackHoldsAnswerConstantAndChecksSpread() {
        var service = new FairnessService(mock(GeminiService.class), rubric, latency);
        var result = service.check("Explain caching", "Caching reduces repeated computation.", 4);
        assertTrue(result.fallback());
        assertEquals(4, result.variants().size());
        assertTrue(result.spreads().stream().noneMatch(FairnessService.Spread::flagged));
        assertThrows(IllegalArgumentException.class, () -> service.check("Question", "Answer", 13));
        var high = rubric.fallback("Explain caching", "Caching reduces repeated computation.", "");
        var low = rubric.fallback("Explain caching", "", "");
        assertTrue(FairnessService.spreads(List.of(new FairnessService.Variant("A", "x", "a", high),
                new FairnessService.Variant("B", "y", "b", low))).getFirst().flagged());
    }

    @Test
    void latencyUsesNearestRankAndLogsFallback() {
        var samples = mock(LatencySampleRepository.class);
        var service = new LatencyService(samples);
        assertEquals("result", service.fallback("test", () -> "result"));
        verify(samples).save(argThat(sample -> sample.getSource().equals("fallback") && sample.isSuccessful()));
        var stats = LatencyService.summarize(new long[]{2, 4, 8, 10}, 1);
        assertEquals(6, stats.meanMs());
        assertEquals(10, stats.p95Ms());
    }

    @Test
    void studyChecksSurveyAndComparesOnlyPairedParticipants() {
        StudyService.validateSurvey(new int[]{1, 2, 3, 4, 5});
        assertThrows(IllegalArgumentException.class, () -> StudyService.validateSurvey(new int[]{1, 2, 3, 4, 6}));
        var repo = mock(InterviewRepository.class);
        var user = User.builder().id(42L).build();
        when(repo.findAll()).thenReturn(List.of(
                Interview.builder().user(user).status("COMPLETED").studyTag("pre").overallScore(5.0).build(),
                Interview.builder().user(user).status("COMPLETED").studyTag("post").overallScore(7.0).build()));
        var comparisons = new StudyService(repo, mock(InterviewQuestionRepository.class), mock(HumanRatingRepository.class)).phases();
        assertEquals(2.0, comparisons.getFirst().change());
    }

    @Test
    void privacyDefaultsOffAndTurningItOffDeletesRecordings() {
        var users = mock(UserRepository.class);
        var recordings = mock(InterviewRecordingRepository.class);
        var user = User.builder().id(42L).username("owner").build();
        when(users.findByUsername("owner")).thenReturn(Optional.of(user));
        when(users.lockByUsername("owner")).thenReturn(Optional.of(user));
        var service = new PrivacyService(users, mock(InterviewRepository.class), mock(InterviewQuestionRepository.class),
                mock(ResumeRepository.class), mock(HumanRatingRepository.class), recordings, mock(SessionRecordingRepository.class));
        assertFalse(service.settings("owner").storeRecordings());
        assertNotNull(service.update("owner", false, true).mediaConsentAt());
        verify(recordings).deleteByOwnerId(42L);
    }

    @Test
    void shareTokensExpireAndCanBeRevoked() {
        var repo = mock(InterviewRepository.class);
        var questionRepo = mock(InterviewQuestionRepository.class);
        var session = Interview.builder().id(1L).status("COMPLETED").user(User.builder().username("owner").build()).build();
        when(repo.lockById(1L)).thenReturn(Optional.of(session));
        when(repo.findByShareDigest(anyString())).thenAnswer(invocation ->
                Objects.equals(session.getShareDigest(), invocation.getArgument(0)) ? Optional.of(session) : Optional.empty());
        var service = new SharingService(repo, questionRepo);
        var link = service.create(1L, "owner");
        assertNotEquals(link.token(), session.getShareDigest());
        assertNotNull(service.report(link.token()));
        session.setShareExpiresAt(Instant.now().minusSeconds(1));
        assertThrows(NoSuchElementException.class, () -> service.report(link.token()));
        service.revoke(1L, "owner");
        assertNull(session.getShareDigest());
    }
}
