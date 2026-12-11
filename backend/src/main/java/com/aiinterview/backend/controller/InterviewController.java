package com.aiinterview.backend.controller;

import com.aiinterview.backend.entity.Interview;
import com.aiinterview.backend.entity.InterviewQuestion;
import com.aiinterview.backend.entity.User;
import com.aiinterview.backend.service.InterviewService;
import com.aiinterview.backend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/interviews")
public class InterviewController {

    @Autowired
    private InterviewService interviewService;

    @Autowired
    private UserService userService;

    @Autowired
    private com.aiinterview.backend.service.RoleCatalog roleCatalog;

    private User getAuthenticatedUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userService.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found in database"));
    }

    @PostMapping("/start")
    public ResponseEntity<?> startInterview(@RequestBody Map<String, String> request) {
        String type = request.getOrDefault("type", "HR");
        String subject = request.getOrDefault("subject", "General");
        
        User user = getAuthenticatedUser();
        roleCatalog.requireRole(user.getTargetCompany(), user.getTargetRole());
        if (!"GAPS".equals(type)) subject = user.getTargetRole();
        Interview interview = interviewService.startInterview(type, subject, user, "en-IN", request.get("studyTag"));
        return ResponseEntity.ok(Map.of("interview", interview, "questions", interviewService.getInterviewQuestions(interview)));
    }

    @PostMapping("/{id}/submit-answer")
    public ResponseEntity<?> submitAnswer(
            @PathVariable("id") Long interviewId,
            @RequestBody Map<String, Object> request) {
        User user = getAuthenticatedUser();
        Interview interview = interviewService.getInterviewById(interviewId)
                .orElseThrow(() -> new NoSuchElementException("Interview not found with ID: " + interviewId));
        if (!interview.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this interview");
        }

        if (request.get("questionId") == null) throw new IllegalArgumentException("Question ID is required");
        Long questionId = Long.valueOf(request.get("questionId").toString());
        String answer = java.util.Objects.toString(request.get("answer"), "");

        @SuppressWarnings("unchecked")
        Map<String, Object> speech = request.get("speech") instanceof Map<?, ?> value ? (Map<String, Object>) value : null;
        String language = request.get("codingLanguage") instanceof String value ? value : null;
        InterviewQuestion question = interviewService.submitAnswer(interviewId, questionId, answer, speech, language);
        return ResponseEntity.ok(question);
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<?> completeInterview(@PathVariable("id") Long interviewId) {
        User user = getAuthenticatedUser();
        Interview interview = interviewService.getInterviewById(interviewId)
                .orElseThrow(() -> new NoSuchElementException("Interview not found with ID: " + interviewId));
        if (!interview.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to complete this interview");
        }
        return ResponseEntity.ok(interviewService.completeInterview(interviewId));
    }

    @GetMapping("/history")
    public ResponseEntity<?> getHistory() {
        User user = getAuthenticatedUser();
        List<Interview> history = interviewService.getHistory(user);
        return ResponseEntity.ok(history);
    }

    @GetMapping("/{id}/feedback")
    public ResponseEntity<?> getFeedback(@PathVariable("id") Long interviewId) {
        User user = getAuthenticatedUser();
        Interview interview = interviewService.getInterviewById(interviewId)
                .orElseThrow(() -> new NoSuchElementException("Interview not found with ID: " + interviewId));
        if (!interview.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to view this interview");
        }

        List<InterviewQuestion> questions = interviewService.getInterviewQuestions(interview);

        Map<String, Object> response = new HashMap<>();
        response.put("interview", interview);
        response.put("questions", questions);
        response.put("referenceAnswers", InterviewService.referenceAnswers(interview, questions));

        return ResponseEntity.ok(response);
    }
}
