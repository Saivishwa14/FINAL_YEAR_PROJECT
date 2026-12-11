package com.aiinterview.backend.service;

import com.aiinterview.backend.entity.*;
import com.aiinterview.backend.repository.*;
import com.fasterxml.jackson.databind.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;

@Service
@lombok.RequiredArgsConstructor
public class StudyService {
    private final InterviewRepository interviews;
    private final InterviewQuestionRepository questions;
    private final HumanRatingRepository ratings;
    private final ObjectMapper json = new ObjectMapper();

    public record PhaseComparison(Long participantId, int preCount, double preMean, int postCount, double postMean, double change) {}

    @Transactional
    public void survey(Long id, String username, int[] values) {
        var interview = interviews.lockById(id).orElseThrow();
        if (!interview.getUser().getUsername().equals(username)) throw new AccessDeniedException("Not your interview");
        if (!"COMPLETED".equals(interview.getStatus())) throw new IllegalArgumentException("Complete the interview first");
        validateSurvey(values);
        interview.setSurveyJson(json.valueToTree(values).toString());
    }

    static void validateSurvey(int[] values) {
        if (values == null || values.length != 5 || Arrays.stream(values).anyMatch(v -> v < 1 || v > 5)) {
            throw new IllegalArgumentException("Enter all five survey ratings from 1 to 5");
        }
    }

    @Transactional(readOnly = true)
    public List<PhaseComparison> phases() {
        var grouped = interviews.findAll().stream().filter(s -> "COMPLETED".equals(s.getStatus()) && s.getOverallScore() != null)
                .collect(Collectors.groupingBy(s -> s.getUser().getId(), TreeMap::new, Collectors.toList()));
        List<PhaseComparison> result = new ArrayList<>();
        grouped.forEach((id, sessions) -> {
            var pre = phase(sessions, "pre");
            var post = phase(sessions, "post");
            if (pre.getCount() > 0 && post.getCount() > 0) {
                result.add(new PhaseComparison(id, (int) pre.getCount(), pre.getAverage(),
                        (int) post.getCount(), post.getAverage(), post.getAverage() - pre.getAverage()));
            }
        });
        return result;
    }

    private DoubleSummaryStatistics phase(List<Interview> sessions, String tag) {
        return sessions.stream().filter(i -> tag.equals(i.getStudyTag())).mapToDouble(Interview::getOverallScore).summaryStatistics();
    }

    @Transactional(readOnly = true)
    public String metricsCsv() {
        StringBuilder csv = new StringBuilder("participant_id,interview_id,question_id,type,difficulty,language,study_tag,"
                + "ai_relevance,ai_technical_depth,ai_structure,ai_clarity,human_relevance_mean,human_technical_depth_mean,"
                + "human_structure_mean,human_clarity_mean,human_count,human_ratings_json,filler_rate,wpm,eye_contact_pct,"
                + "eye_contact_samples,volume_rms,fluency,long_pause_proxy,generation_ms,evaluation_ms,generation_fallback,"
                + "evaluation_fallback,fallback_used\n");
        var byQuestion = ratings.findAll().stream().collect(Collectors.groupingBy(HumanRating::getQuestionId));
        for (InterviewQuestion q : questions.findAll()) {
            Interview i = q.getInterview();
            var ai = read(q.getRubricJson()).path("criteria");
            var human = byQuestion.getOrDefault(q.getId(), List.of());
            Double[] means = new Double[4];
            for (int k = 0; k < means.length; k++) {
                int index = k;
                means[k] = human.isEmpty() ? null : human.stream().mapToDouble(r -> r.scores()[index]).average().orElseThrow();
            }
            var speech = read(q.getSpeechJson());
            Boolean fallback = q.getGenerationFallback() == null && q.getFallbackUsed() == null ? null
                    : Boolean.TRUE.equals(q.getGenerationFallback()) || Boolean.TRUE.equals(q.getFallbackUsed());
            Csv.row(csv, i.getUser().getId(), i.getId(), q.getId(), i.getType(), q.getDifficulty(), i.getLanguage(), i.getStudyTag(),
                    number(ai.path(0), "score"), number(ai.path(1), "score"), number(ai.path(2), "score"), number(ai.path(3), "score"),
                    means[0], means[1], means[2], means[3], human.size(),
                    json.valueToTree(human.stream().map(HumanRating::scores).toList()).toString(),
                    number(speech, "fillerRate"), number(speech, "wordsPerMinute"), number(speech, "eyeContactPercent"),
                    number(speech, "eyeContactSamples"), number(speech, "volumeRms"), number(speech, "fluency"), number(speech, "longPauses"),
                    q.getGenerationLatencyMs(), q.getEvaluationLatencyMs(), q.getGenerationFallback(), q.getFallbackUsed(), fallback);
        }
        return csv.toString();
    }

    @Transactional(readOnly = true)
    public String surveysCsv() {
        StringBuilder csv = new StringBuilder("participant_id,interview_id,study_tag,usefulness,accuracy,clarity,confidence_gain,willingness_to_reuse\n");
        for (Interview i : interviews.findAll()) {
            var values = read(i.getSurveyJson());
            if (values.isArray() && values.size() == 5) {
                Csv.row(csv, i.getUser().getId(), i.getId(), i.getStudyTag(), values.get(0).asInt(),
                        values.get(1).asInt(), values.get(2).asInt(), values.get(3).asInt(), values.get(4).asInt());
            }
        }
        return csv.toString();
    }

    private Number number(JsonNode node, String key) {
        var value = node.path(key);
        return value.isNumber() ? value.numberValue() : null;
    }

    private JsonNode read(String value) {
        if (value == null) return json.getNodeFactory().missingNode();
        try {
            return json.readTree(value);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Invalid stored research data", e);
        }
    }
}
