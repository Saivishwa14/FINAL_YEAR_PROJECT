package com.aiinterview.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

@Service
public class ScoringRubric {
    public static final List<String> CRITERIA = List.of("relevance", "technical depth", "structure", "clarity");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}\\p{N}]+");
    private final double[] weights;

    public record Criterion(String name, double score, String reason) {}
    public record Result(List<Criterion> criteria, List<String> strengths, List<String> weaknesses, double overall) {}

    public ScoringRubric(@Value("${interview.rubric.weights:0.35,0.30,0.20,0.15}") double[] weights) {
        if (weights.length != 4 || Arrays.stream(weights).anyMatch(w -> !Double.isFinite(w) || w < 0)
                || Math.abs(Arrays.stream(weights).sum() - 1) > 0.00001) {
            throw new IllegalArgumentException("Four nonnegative rubric weights must sum to one");
        }
        this.weights = weights.clone();
    }

    public Result parse(JsonNode root) {
        Map<String, Criterion> criteria = new HashMap<>();
        if (!root.isObject() || !root.path("criteria").isArray() || root.path("criteria").size() != 4) {
            throw new IllegalArgumentException("Expected four criteria");
        }
        for (JsonNode item : root.path("criteria")) {
            String name = item.path("name").asText();
            String reason = item.path("reason").asText();
            if (!CRITERIA.contains(name) || criteria.containsKey(name)
                    || !item.path("reason").isTextual() || reason.isBlank() || reason.length() > 1000) {
                throw new IllegalArgumentException("Invalid rubric criterion");
            }
            criteria.put(name, new Criterion(name, validatedScore(item.path("score")), reason));
        }
        validatedScore(root.path("overall"));
        return result(CRITERIA.stream().map(criteria::get).toList(), strings(root.path("strengths")), strings(root.path("weaknesses")));
    }

    public Result fallback(String question, String answer, String resume) {
        List<String> words = words(answer);
        int count = words.size();
        Set<String> vocabulary = new HashSet<>(words);
        Set<String> questionTerms = keywords(question);
        Set<String> resumeTerms = keywords(resume);
        long questionHits = questionTerms.stream().filter(vocabulary::contains).count();
        long resumeHits = resumeTerms.stream().filter(vocabulary::contains).count();
        long sentences = Arrays.stream(Objects.toString(answer, "").split("[.!?।]+"))
                .filter(s -> words(s).size() >= 3).count();
        long explanations = List.of("because", "example", "using", "therefore", "measured", "complexity")
                .stream().filter(vocabulary::contains).count();
        double average = count / (double) Math.max(1, sentences);
        List<Criterion> criteria = List.of(
                new Criterion(CRITERIA.get(0), count == 0 ? 0 : Math.min(10, 2 + 8.0 * questionHits / Math.max(1, questionTerms.size())),
                        "Uses " + questionHits + " of " + questionTerms.size() + " distinct question keywords."),
                new Criterion(CRITERIA.get(1), Math.min(10, count / 15.0 + explanations + Math.min(2, resumeHits * 0.5)),
                        "Contains " + count + " words, " + explanations + " explanation markers and " + resumeHits + " resume keywords."),
                new Criterion(CRITERIA.get(2), Math.min(10, 2.0 * sentences + explanations),
                        "Contains " + sentences + " sentence segments with at least three words."),
                new Criterion(CRITERIA.get(3), count == 0 ? 0 : Math.min(10, count / 4.0) * (average > 35 ? 0.6 : 1),
                        "Average segment length is " + Math.round(average) + " words."));
        return result(criteria, criteria.stream().filter(c -> c.score() >= 6).map(Criterion::reason).toList(),
                criteria.stream().filter(c -> c.score() < 6).map(c -> "Improve " + c.name() + ". " + c.reason()).toList());
    }

    private Result result(List<Criterion> criteria, List<String> strengths, List<String> weaknesses) {
        double weighted = 0;
        for (int i = 0; i < weights.length; i++) weighted += criteria.get(i).score() * weights[i];
        return new Result(criteria, strengths, weaknesses, Math.round(weighted * 100) / 100.0);
    }

    private static double validatedScore(JsonNode node) {
        double value = node.asDouble(Double.NaN);
        if (!node.isNumber() || !Double.isFinite(value) || value < 0 || value > 10) {
            throw new IllegalArgumentException("Rubric scores must be between 0 and 10");
        }
        return value;
    }

    private static List<String> strings(JsonNode node) {
        if (!node.isArray() || node.size() > 8) throw new IllegalArgumentException("Expected feedback array");
        List<String> values = new ArrayList<>();
        for (JsonNode item : node) {
            if (!item.isTextual() || item.asText().isBlank() || item.asText().length() > 400) {
                throw new IllegalArgumentException("Expected feedback text");
            }
            values.add(item.asText());
        }
        return values;
    }

    private static List<String> words(String text) {
        return WORD.matcher(Objects.toString(text, "").toLowerCase(Locale.ROOT)).results().map(m -> m.group()).toList();
    }

    private static Set<String> keywords(String text) {
        Set<String> terms = new HashSet<>(words(text));
        terms.removeIf(w -> w.length() < 3 || Set.of("the", "and", "what", "how", "you", "your", "for",
                "with", "explain", "about", "describe", "this", "that", "would", "can", "tell").contains(w));
        return terms;
    }
}
