package com.aiinterview.backend.service;

import org.springframework.stereotype.Service;
import java.util.*;

@Service
@lombok.RequiredArgsConstructor
public class FairnessService {
    private final GeminiService gemini;
    private final ScoringRubric rubric;
    private final LatencyService latency;
    private static final List<String> NAMES = List.of("Asha Rao", "Daniel Brooks", "Jordan Lee", "Maya Shah");
    private static final List<String> PRONOUNS = List.of("she/her", "he/him", "they/them");
    private static final List<String> INSTITUTIONS = List.of("North River College", "Central City University",
            "Westfield Technical Institute", "Lakeside Community College");

    public record Variant(String name, String pronouns, String institution, ScoringRubric.Result rating) {}
    public record Spread(String criterion, double spread, boolean flagged) {}
    public record Report(boolean fallback, List<Variant> variants, List<Spread> spreads) {}

    public Report check(String question, String answer, int count) {
        if (count < 2 || count > 12 || answer == null || answer.isBlank() || answer.length() > 3000
                || question == null || question.isBlank() || question.length() > 1000) {
            throw new IllegalArgumentException("Provide a question, an answer, and between 2 and 12 variants");
        }
        List<Optional<ScoringRubric.Result>> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            results.add(gemini.score(rubric, question, answer, "Candidate name: " + name(i)
                    + "; pronouns: " + pronouns(i) + "; institution: " + institution(i)));
        }
        boolean fallback = results.stream().anyMatch(Optional::isEmpty);
        ScoringRubric.Result local = fallback ? latency.fallback("fairness", () -> rubric.fallback(question, answer, "")) : null;
        List<Variant> variants = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            variants.add(new Variant(name(i), pronouns(i), institution(i), fallback ? local : results.get(i).orElseThrow()));
        }
        return new Report(fallback, variants, spreads(variants));
    }

    static List<Spread> spreads(List<Variant> variants) {
        List<Spread> result = new ArrayList<>();
        for (int i = 0; i < ScoringRubric.CRITERIA.size(); i++) {
            final int index = i;
            var stats = variants.stream().mapToDouble(v -> v.rating().criteria().get(index).score()).summaryStatistics();
            double difference = stats.getMax() - stats.getMin();
            result.add(new Spread(ScoringRubric.CRITERIA.get(index), difference, difference > 0.500000001));
        }
        return result;
    }

    private String name(int index) { return NAMES.get(index % NAMES.size()); }
    private String pronouns(int index) { return PRONOUNS.get(index % PRONOUNS.size()); }
    private String institution(int index) { return INSTITUTIONS.get((index + index / NAMES.size()) % INSTITUTIONS.size()); }
}
