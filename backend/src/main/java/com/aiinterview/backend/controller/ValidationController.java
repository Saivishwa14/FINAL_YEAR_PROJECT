package com.aiinterview.backend.controller;

import com.aiinterview.backend.entity.*;
import com.aiinterview.backend.repository.*;
import com.aiinterview.backend.service.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import java.security.Principal;
import java.util.*;

@RestController
@RequestMapping("/api/validation")
@lombok.RequiredArgsConstructor
public class ValidationController {
    private final InterviewQuestionRepository questions;
    private final HumanRatingRepository ratings;
    private final UserRepository users;
    private final ValidationStatistics statistics;
    private final com.fasterxml.jackson.databind.ObjectMapper json = new com.fasterxml.jackson.databind.ObjectMapper();

    record BlindQuestion(Long id, String question, String answer) {}
    record RatingInput(String raterName, double[] scores) {}
    record RatedPair(Long questionId, double[] ai, double[] human) {}

    @GetMapping("/questions")
    public List<BlindQuestion> questions() {
        return questions.findAll().stream().filter(q -> q.getRubricJson() != null && q.getCandidateAnswer() != null)
                .map(q -> new BlindQuestion(q.getId(), q.getQuestionText(), q.getCandidateAnswer())).toList();
    }

    @PostMapping("/questions/{id}")
    @Transactional
    public void rate(@PathVariable Long id, @RequestBody RatingInput input, Principal principal) {
        var question = questions.lockById(id).orElseThrow();
        if (question.getRubricJson() == null || question.getCandidateAnswer() == null) throw new NoSuchElementException();
        if (input.raterName() == null || input.raterName().isBlank() || input.raterName().length() > 100
                || input.scores() == null || input.scores().length != 4
                || Arrays.stream(input.scores()).anyMatch(s -> !Double.isFinite(s) || s < 0 || s > 10)) {
            throw new IllegalArgumentException("Enter a rater name and four scores between 0 and 10");
        }
        Long userId = users.findByUsername(principal.getName()).orElseThrow().getId();
        HumanRating rating = ratings.findByQuestionIdAndRaterId(id, userId).orElseGet(HumanRating::new);
        rating.setQuestionId(id);
        rating.setRaterId(userId);
        rating.setRaterName(input.raterName().strip());
        rating.setRelevance(input.scores()[0]);
        rating.setTechnicalDepth(input.scores()[1]);
        rating.setStructure(input.scores()[2]);
        rating.setClarity(input.scores()[3]);
        ratings.save(rating);
    }

    @GetMapping("/report")
    public Map<String, ValidationStatistics.Agreement> report() {
        Map<String, ValidationStatistics.Agreement> result = new LinkedHashMap<>();
        List<RatedPair> pairs = pairs();
        for (int i = 0; i < ScoringRubric.CRITERIA.size(); i++) {
            final int index = i;
            result.put(ScoringRubric.CRITERIA.get(i), statistics.compare(
                    pairs.stream().mapToDouble(p -> p.ai()[index]).toArray(),
                    pairs.stream().mapToDouble(p -> p.human()[index]).toArray()));
        }
        return result;
    }

    @GetMapping(value = "/report.csv", produces = "text/csv")
    public org.springframework.http.ResponseEntity<String> csv() {
        StringBuilder csv = new StringBuilder("criterion,n,pearson,spearman,mean_absolute_error,kappa\n");
        report().forEach((criterion, a) -> Csv.row(csv, criterion, a.n(), a.pearson(), a.spearman(), a.meanAbsoluteError(), a.kappa()));
        return Csv.download("validation.csv", csv.toString());
    }

    private List<RatedPair> pairs() {
        Map<Long, InterviewQuestion> byId = new HashMap<>();
        questions.findAll().forEach(q -> byId.put(q.getId(), q));
        List<RatedPair> result = new ArrayList<>();
        for (HumanRating r : ratings.findAll()) {
            InterviewQuestion q = byId.get(r.getQuestionId());
            if (q == null || q.getRubricJson() == null) continue;
            try {
                var criteria = json.readTree(q.getRubricJson()).path("criteria");
                double[] ai = new double[4];
                Arrays.setAll(ai, i -> criteria.get(i).path("score").asDouble());
                result.add(new RatedPair(r.getQuestionId(), ai, r.scores()));
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new IllegalStateException("Invalid stored rubric", e);
            }
        }
        return result;
    }
}
