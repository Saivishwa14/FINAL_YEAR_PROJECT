package com.aiinterview.backend.service;

import com.aiinterview.backend.entity.*;
import com.aiinterview.backend.repository.InterviewQuestionRepository;
import com.aiinterview.backend.repository.InterviewRepository;
import com.aiinterview.backend.repository.ResumeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class InterviewService {

    @Autowired
    private ScoringRubric scoringRubric;

    @Autowired
    private BehavioralFeedback behavioralFeedback;

    @Autowired
    private AnswerRewrite answerRewrite;

    @Autowired
    private LatencyService latency;

    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewQuestionRepository interviewQuestionRepository;

    @Autowired
    private ResumeRepository resumeRepository;

    @Autowired
    private GeminiService geminiService;

    @Autowired
    private RoleCatalog roleCatalog;

    @Transactional
    public Interview startInterview(String type, String subject, User user) {
        return startInterview(type, subject, user, "en-IN", null);
    }

    @Transactional
    public Interview startInterview(String type, String subject, User user, String language, String studyTag) {
        if (type == null || type.isBlank() || type.length() > 30 || subject == null || subject.isBlank() || subject.length() > 255) {
            throw new IllegalArgumentException("Enter an interview type and a subject of up to 255 characters");
        }
        if (language == null || !List.of("en-IN", "en-US", "hi-IN", "te-IN").contains(language)) {
            throw new IllegalArgumentException("Unsupported interview language");
        }
        if (studyTag != null && !List.of("pre", "post").contains(studyTag)) {
            throw new IllegalArgumentException("Study tag must be pre or post");
        }
        // Save Interview Session
        Interview interview = Interview.builder()
                .user(user)
                .type(type)
                .subject(subject)
                .language(language)
                .studyTag(studyTag)
                .status("STARTED")
                .createdAt(LocalDateTime.now())
                .build();

        Interview savedInterview = interviewRepository.save(interview);

        generate(savedInterview, 1, "medium", null);

        return savedInterview;
    }

    @Transactional
    public InterviewQuestion submitAnswer(Long interviewId, Long questionId, String answer, Double confidence, Double eyeContact) {
        return submitAnswer(interviewId, questionId, answer, null);
    }

    @Transactional
    public InterviewQuestion submitAnswer(Long interviewId, Long questionId, String answer, Map<String, Object> speech) {
        return submitAnswer(interviewId, questionId, answer, speech, null);
    }

    @Transactional
    public InterviewQuestion submitAnswer(Long interviewId, Long questionId, String answer, Map<String, Object> speech, String language) {
        interviewRepository.lockById(interviewId).orElseThrow();
        InterviewQuestion q = interviewQuestionRepository.lockById(questionId)
                .orElseThrow(() -> new IllegalArgumentException("Question not found with ID: " + questionId));
        if (!q.getInterview().getId().equals(interviewId)) {
            throw new IllegalArgumentException("Question does not belong to interview " + interviewId);
        }

        if (q.getScore() == null && speech != null) {
            String serialized = objectMapper.valueToTree(speech).toString();
            if (serialized.length() > 2000) throw new IllegalArgumentException("Speech metrics are too large");
            q.setSpeechJson(serialized);
        }
        if (q.getScore() == null && "CODING".equalsIgnoreCase(q.getInterview().getType())) {
            if (language != null && !HostedCompiler.supports(language)) {
                throw new IllegalArgumentException("Unsupported coding language");
            }
            q.setCodingLanguage(language == null ? "javascript" : language);
        }
        return evaluateAndSaveAnswer(q, answer);
    }

    @Transactional
    public InterviewQuestion submitAnswer(Long questionId, String answer, Double confidence, Double eyeContact) {
        InterviewQuestion q = interviewQuestionRepository.findById(questionId)
                .orElseThrow(() -> new IllegalArgumentException("Question not found with ID: " + questionId));
        return submitAnswer(q.getInterview().getId(), questionId, answer, null);
    }

    private InterviewQuestion evaluateAndSaveAnswer(InterviewQuestion q, String answer) {
        if (q.getScore() != null) return q;
        if (!"STARTED".equals(q.getInterview().getStatus())) throw new IllegalArgumentException("Interview is closed");
        int maxLength = "CODING".equalsIgnoreCase(q.getInterview().getType()) ? 20000 : 3000;
        if (answer == null || answer.length() > maxLength) {
            throw new IllegalArgumentException("Answer must be at most " + maxLength + " characters");
        }
        long started = System.nanoTime();
        String resume = resumeRepository.findFirstByUserOrderByUploadedAtDesc(q.getInterview().getUser())
                .map(Resume::getExtractedText).filter(ResumeService::hasReadableText).orElse("");
        var ai = geminiService.score(scoringRubric, q.getQuestionText(), answer, resume);
        var evaluation = ai.orElseGet(() -> latency.fallback("rubric",
                () -> scoringRubric.fallback(q.getQuestionText(), answer, resume)));

        q.setCandidateAnswer(answer);
        q.setScore(evaluation.overall());
        q.setFallbackUsed(ai.isEmpty());
        q.setRubricJson(objectMapper.valueToTree(evaluation).toString());
        if (List.of("HR", "BEHAVIORAL").contains(q.getInterview().getType().toUpperCase(java.util.Locale.ROOT))) {
            var star = behavioralFeedback.analyze(q.getQuestionText(), answer);
            q.setStarJson(objectMapper.valueToTree(star).toString());
            q.setFallbackUsed(q.getFallbackUsed() || star.fallback());
        }
        q.setEvaluationFeedback(String.join(" ", evaluation.weaknesses().isEmpty()
                ? evaluation.strengths() : evaluation.weaknesses()));
        if (evaluation.overall() < 6) {
            var rewrite = answerRewrite.suggest(q.getQuestionText(), answer);
            q.setRewriteJson(objectMapper.valueToTree(rewrite).toString());
            q.setFallbackUsed(q.getFallbackUsed() || rewrite.checklist());
        }
        q.setEvaluationLatencyMs((System.nanoTime() - started) / 1_000_000);

        interviewQuestionRepository.save(q);
        var questions = getInterviewQuestions(q.getInterview());
        double[] scores = questions.stream().filter(item -> item.getScore() != null).mapToDouble(InterviewQuestion::getScore).toArray();
        q.getInterview().setRunningScore(java.util.Arrays.stream(scores).average().orElse(0));
        if (q.getDisplayOrder() < 5 && questions.size() == q.getDisplayOrder()) {
            double recent = scores.length == 1 ? scores[0] : (scores[scores.length - 1] + scores[scores.length - 2]) / 2;
            generate(q.getInterview(), q.getDisplayOrder() + 1, nextDifficulty(q.getDifficulty(), recent), q);
        }
        return q;
    }

    static String nextDifficulty(String current, double score) {
        var levels = List.of("easy", "medium", "hard");
        int index = current == null ? 1 : levels.indexOf(current);
        return levels.get(Math.max(0, Math.min(2, index + (score >= 7 ? 1 : score <= 4 ? -1 : 0))));
    }

    private void generate(Interview interview, int order, String difficulty, InterviewQuestion previous) {
        long started = System.nanoTime();
        String type = interview.getType().toUpperCase(java.util.Locale.ROOT);
        if (List.of("HR", "BEHAVIORAL").contains(type)) {
            String question = LocalQuestions.behavioral(order);
            latency.record("question", "static", started, true);
            saveQuestion(interview, order, null, new LocalQuestions.Exercise(question, LocalQuestions.behavioralAnswer(order), null, null), false, started);
            return;
        }
        if (List.of("CODING", "APTITUDE").contains(type)) {
            int variant = LocalQuestions.variant(interview.getId(), order, 5);
            var exercise = "CODING".equals(type) ? LocalQuestions.codingExercise(interview.getId(), order, difficulty)
                    : new LocalQuestions.Exercise(LocalQuestions.generate(type, "", interview.getId(), variant, difficulty, null),
                            LocalQuestions.aptitudeAnswer(interview.getId(), variant), null, null);
            latency.record("question", "generated_locally", started, true);
            saveQuestion(interview, order, difficulty, exercise, false, started);
            return;
        }
        var user = interview.getUser();
        String resume = resumeRepository.findFirstByUserOrderByUploadedAtDesc(user)
                .map(Resume::getExtractedText).filter(ResumeService::hasReadableText).orElse("");
        String focus = interview.getSubject();
        if ("GAPS".equals(type)) {
            var terms = focus.split(", ");
            focus = terms[(order - 1) % terms.length];
        } else if ("TECHNICAL".equals(type)) {
            var target = roleCatalog.findRole(user.getTargetCompany(), user.getTargetRole());
            if (target.isPresent()) {
                var skills = target.get().skills();
                focus = skills.get(LocalQuestions.variant(interview.getId(), order, skills.size()) - 1).name();
            }
        }
        final String questionFocus = focus;
        var ai = geminiService.strictJson("question", """
                Generate one %s difficulty %s interview question in English. Use the input data as context only.
                Subject: %s. Target company: %s. Designated role: %s. Resume: %s
                Variation key: %d-%d. Use it to vary the scenario or numeric inputs across sessions.
                Previous question: %s. Previous answer: %s
                Keep the question centered on the subject. Include concrete inputs and a complete, solvable task
                for coding or aptitude. Use the previous answer for a follow-up when it fits this interview type.
                Ask a different question than the previous one.
                Output {"question":"...","referenceAnswer":"A concise worked example addressing the question."}.
                """.formatted(difficulty, type, questionFocus, user.getTargetCompany(), user.getTargetRole(), resume,
                interview.getId(), order,
                previous == null ? "" : previous.getQuestionText(), previous == null ? "" : previous.getCandidateAnswer()), root -> {
            var question = root.path("question");
            var answer = root.path("referenceAnswer");
            if (!question.isTextual() || question.asText().isBlank() || question.asText().length() > 1000
                    || !answer.isTextual() || answer.asText().isBlank() || answer.asText().length() > 2000
                    || (previous != null && question.asText().strip().equalsIgnoreCase(previous.getQuestionText().strip()))) {
                throw new IllegalArgumentException("Invalid generated question");
            }
            return new LocalQuestions.Exercise(question.asText(), answer.asText(), null, null);
        });
        var content = ai.orElseGet(() -> latency.fallback("question", () -> {
            if ("GAPS".equals(type) && !TechnicalReferences.covers(questionFocus)) {
                return new LocalQuestions.Exercise(LocalQuestions.generate(type, questionFocus, interview.getId(),
                        order, difficulty, null), "For " + questionFocus
                        + ", describe a concrete use case, explain your implementation, and demonstrate how you verified the outcome. Include a failure case and a trade-off.", null, null);
            }
            return TechnicalReferences.exercise(questionFocus, order, difficulty);
        }));
        saveQuestion(interview, order, difficulty, content, ai.isEmpty(), started);
    }

    private void saveQuestion(Interview interview, int order, String difficulty, LocalQuestions.Exercise content, boolean fallback, long started) {
        interviewQuestionRepository.save(InterviewQuestion.builder().interview(interview).displayOrder(order)
                .difficulty(difficulty).questionText(content.question()).sampleAnswer(content.answer())
                .exampleInput(content.input()).exampleOutput(content.output()).generationFallback(fallback)
                .generationLatencyMs((System.nanoTime() - started) / 1_000_000).build());
    }

    public static Map<Long, String> referenceAnswers(Interview interview, List<InterviewQuestion> questions) {
        if (!"COMPLETED".equals(interview.getStatus())) return Map.of();
        var answers = new java.util.LinkedHashMap<Long, String>();
        for (var question : questions) {
            String answer = question.getSampleAnswer();
            if (answer == null && "APTITUDE".equalsIgnoreCase(interview.getType()) && question.getDifficulty() != null) {
                int order = question.getDisplayOrder();
                var generated = LocalQuestions.generate("APTITUDE", "", interview.getId(), order, question.getDifficulty(), null);
                if (generated.equals(question.getQuestionText())) answer = LocalQuestions.aptitudeAnswer(interview.getId(), order);
            }
            if (answer != null) answers.put(question.getId(), answer);
        }
        return answers;
    }

    @Transactional
    public Interview completeInterview(Long interviewId) {
        Interview interview = interviewRepository.lockById(interviewId)
                .orElseThrow(() -> new IllegalArgumentException("Interview not found with ID: " + interviewId));

        List<InterviewQuestion> questions = interviewQuestionRepository.findByInterviewOrderByDisplayOrderAsc(interview);

        double totalScore = 0.0;
        int count = 0;

        for (InterviewQuestion q : questions) {
            if (q.getScore() != null) {
                totalScore += q.getScore();
                count++;
            }
        }

        if (count > 0) {
            double avgScore = totalScore / count;

            // Map standard dimensions
            interview.setOverallScore(Math.round(avgScore * 10.0) / 10.0);
            interview.setConfidenceScore(null);
            interview.setEyeContactScore(null);
            
            double commScore = criterionAverage(questions, 3, avgScore);
            interview.setCommunicationScore(Math.round(commScore * 10.0) / 10.0);

            // Technical score maps directly to domain logic accuracy
            interview.setTechnicalScore(criterionAverage(questions, 1, avgScore));

            // Construct brief overall suggestion
            String feedbackSummary;
            if (avgScore >= 8.0) {
                feedbackSummary = "Your answers scored strongly across the rubric. Review the individual criteria to refine your next practice session.";
            } else if (avgScore >= 6.0) {
                feedbackSummary = "Review individual criterion scores and practice adding specific examples and explanations where suggested.";
            } else {
                feedbackSummary = "Review your lowest rubric criteria and practice using a direct explanation and a specific example.";
            }
            interview.setFeedback(feedbackSummary);
        } else {
            // Unanswered interview
            interview.setOverallScore(0.0);
            interview.setConfidenceScore(null);
            interview.setEyeContactScore(null);
            interview.setCommunicationScore(0.0);
            interview.setTechnicalScore(0.0);
            interview.setFeedback("Interview completed with no answers recorded.");
        }

        interview.setStatus("COMPLETED");
        var delivery = new java.util.LinkedHashMap<String, Double>();
        for (String metric : List.of("eyeContactPercent", "volumeRms", "fluency", "fillerRate", "wordsPerMinute")) {
            var mean = questions.stream().filter(q -> q.getSpeechJson() != null)
                    .map(q -> json(q.getSpeechJson()).path(metric)).filter(node -> node.isNumber())
                    .mapToDouble(node -> node.asDouble()).average();
            if (mean.isPresent()) delivery.put(metric, mean.getAsDouble());
        }
        interview.setDeliveryJson(objectMapper.valueToTree(delivery).toString());
        return interviewRepository.save(interview);
    }

    public List<Interview> getHistory(User user) {
        return interviewRepository.findByUserOrderByCreatedAtDesc(user);
    }

    private double criterionAverage(List<InterviewQuestion> questions, int index, double otherwise) {
        return questions.stream().filter(q -> q.getRubricJson() != null)
                .mapToDouble(q -> json(q.getRubricJson()).path("criteria").get(index).path("score").asDouble())
                .average().orElse(otherwise);
    }

    private com.fasterxml.jackson.databind.JsonNode json(String value) {
        try {
            return objectMapper.readTree(value);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Invalid stored measurement", e);
        }
    }

    public Optional<Interview> getInterviewById(Long id) {
        return interviewRepository.findById(id);
    }

    public List<InterviewQuestion> getInterviewQuestions(Interview interview) {
        return interviewQuestionRepository.findByInterviewOrderByDisplayOrderAsc(interview);
    }
}
