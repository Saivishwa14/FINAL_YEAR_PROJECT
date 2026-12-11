package com.aiinterview.backend.service;

import com.aiinterview.backend.entity.*;
import com.aiinterview.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.time.Instant;
import java.util.*;

@Service
@lombok.RequiredArgsConstructor
public class PrivacyService {
    private final UserRepository users;
    private final InterviewRepository interviews;
    private final InterviewQuestionRepository questions;
    private final ResumeRepository resumes;
    private final HumanRatingRepository ratings;
    private final InterviewRecordingRepository recordings;
    private final SessionRecordingRepository sessionRecordings;

    public record Settings(boolean storeRecordings, Instant mediaConsentAt) {}

    public Settings settings(String username) {
        return settings(users.findByUsername(username).orElseThrow());
    }

    @Transactional
    public Settings update(String username, Boolean store, boolean consent) {
        User user = users.lockByUsername(username).orElseThrow();
        if (store != null) {
            user.setStoreRecordings(store);
            if (!store) {
                recordings.deleteByOwnerId(user.getId());
                sessionRecordings.deleteByOwnerId(user.getId());
            }
        }
        if (consent) user.setMediaConsentAt(Instant.now());
        return settings(user);
    }

    @Transactional
    public void record(String username, Long questionId, String mime, byte[] bytes) {
        User user = users.lockByUsername(username).orElseThrow();
        if (!Boolean.TRUE.equals(user.getStoreRecordings()) || user.getMediaConsentAt() == null) {
            throw new AccessDeniedException("Recording storage is disabled");
        }
        var question = questions.findById(questionId).orElseThrow();
        if (!question.getInterview().getUser().getId().equals(user.getId())) throw new AccessDeniedException("Not your interview");
        if (mime == null || !mime.matches("(?i)(video|audio)/(webm|mp4|ogg)(;[^\\r\\n]{0,100})?")
                || bytes.length == 0 || bytes.length > 8_000_000) {
            throw new IllegalArgumentException("Expected a WebM, MP4 or Ogg recording under 8 MB");
        }
        var recording = new InterviewRecording();
        recording.setQuestionId(questionId);
        recording.setOwnerId(user.getId());
        recording.setMimeType(mime);
        recording.setContents(bytes);
        recordings.save(recording);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> export(String username) {
        User user = users.findByUsername(username).orElseThrow();
        List<Map<String, Object>> reports = new ArrayList<>();
        List<Long> receivedIds = new ArrayList<>();
        for (Interview interview : interviews.findByUserOrderByCreatedAtDesc(user)) {
            var items = questions.findByInterviewOrderByDisplayOrderAsc(interview);
            items.forEach(item -> receivedIds.add(item.getId()));
            var report = new LinkedHashMap<String, Object>();
            report.put("interview", interview);
            report.put("questions", items);
            report.put("referenceAnswers", InterviewService.referenceAnswers(interview, items));
            if (interview.getSurveyJson() != null) report.put("survey", interview.getSurveyJson());
            reports.add(report);
        }
        return Map.of("profile", Map.of("username", user.getUsername(), "email", user.getEmail(),
                        "createdAt", user.getCreatedAt(), "privacy", settings(user)),
                "resumes", resumes.findByUser(user), "interviews", reports,
                "ratings", ratings.findByQuestionIdInOrRaterId(receivedIds, user.getId()),
                "recordings", recordings.findByOwnerId(user.getId()),
                "sessionRecordings", sessionRecordings.findByOwnerId(user.getId()));
    }

    @Transactional
    public void delete(String username) {
        User user = users.lockByUsername(username).orElseThrow();
        recordings.deleteByOwnerId(user.getId());
        sessionRecordings.deleteByOwnerId(user.getId());
        List<Interview> sessions = interviews.findByUserOrderByCreatedAtDesc(user);
        for (Interview interview : sessions) {
            interviews.lockById(interview.getId()).orElseThrow();
            var items = questions.findByInterviewOrderByDisplayOrderAsc(interview);
            items.forEach(question -> questions.lockById(question.getId()).orElseThrow());
            if (!items.isEmpty()) ratings.deleteByQuestionIdIn(items.stream().map(InterviewQuestion::getId).toList());
            questions.deleteAll(items);
        }
        ratings.deleteByRaterId(user.getId());
        questions.flush();
        interviews.deleteAll(sessions);
        resumes.deleteAll(resumes.findByUser(user));
    }

    private Settings settings(User user) {
        return new Settings(Boolean.TRUE.equals(user.getStoreRecordings()), user.getMediaConsentAt());
    }

    @Transactional
    public void recordSession(String username, Long interviewId, UUID id, String mime, byte[] bytes) {
        User user = users.lockByUsername(username).orElseThrow();
        if (!Boolean.TRUE.equals(user.getStoreRecordings()) || user.getMediaConsentAt() == null) {
            throw new AccessDeniedException("Recording storage is disabled");
        }
        requireOwner(user, interviewId);
        var existing = sessionRecordings.findById(id);
        if (existing.isPresent()) {
            var saved = existing.get();
            if (saved.getOwnerId().equals(user.getId()) && saved.getInterviewId().equals(interviewId)) return;
            throw new AccessDeniedException("Recording identifier is unavailable");
        }
        if (mime == null || !mime.matches("(?i)(video|audio)/(webm|mp4|ogg)(;[^\\r\\n]{0,100})?")
                || bytes.length == 0 || bytes.length > 8_000_000) {
            throw new IllegalArgumentException("Expected a WebM, MP4 or Ogg clip under 8 MB");
        }
        var recording = new SessionRecording();
        recording.setId(id);
        recording.setOwnerId(user.getId());
        recording.setInterviewId(interviewId);
        recording.setCreatedAt(Instant.now());
        recording.setMimeType(mime.split(";", 2)[0].toLowerCase(Locale.ROOT));
        recording.setContents(bytes);
        sessionRecordings.save(recording);
    }

    @Transactional(readOnly = true)
    public List<SessionRecordingRepository.Summary> sessionClips(String username, Long interviewId) {
        var user = users.findByUsername(username).orElseThrow();
        requireOwner(user, interviewId);
        return sessionRecordings.findByOwnerIdAndInterviewIdOrderByCreatedAtAsc(user.getId(), interviewId);
    }

    @Transactional(readOnly = true)
    public SessionRecording sessionClip(String username, UUID id) {
        var user = users.findByUsername(username).orElseThrow();
        return sessionRecordings.findByIdAndOwnerId(id, user.getId()).orElseThrow();
    }

    private void requireOwner(User user, Long interviewId) {
        var interview = interviews.findById(interviewId).orElseThrow();
        if (!interview.getUser().getId().equals(user.getId())) throw new AccessDeniedException("Not your interview");
    }

    @Transactional(readOnly = true)
    public List<SessionRecordingRepository.Summary> recordingLibrary(String username) {
        var user = users.findByUsername(username).orElseThrow();
        return sessionRecordings.findByOwnerIdOrderByCreatedAtDesc(user.getId());
    }
}
