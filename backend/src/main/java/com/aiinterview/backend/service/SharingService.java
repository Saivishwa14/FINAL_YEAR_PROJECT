package com.aiinterview.backend.service;

import com.aiinterview.backend.entity.Interview;
import com.aiinterview.backend.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@lombok.RequiredArgsConstructor
public class SharingService {
    private final InterviewRepository interviews;
    private final InterviewQuestionRepository questions;
    private final SecureRandom random = new SecureRandom();

    public record Link(String token, Instant expiresAt) {}

    @Transactional
    public Link create(Long id, String owner) {
        var session = owned(id, owner);
        if (!"COMPLETED".equals(session.getStatus())) throw new IllegalArgumentException("Complete the interview first");
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expires = Instant.now().plus(7, ChronoUnit.DAYS);
        session.setShareDigest(digest(token));
        session.setShareExpiresAt(expires);
        return new Link(token, expires);
    }

    @Transactional
    public void revoke(Long id, String owner) {
        Interview session = owned(id, owner);
        session.setShareDigest(null);
        session.setShareExpiresAt(null);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> report(String token) {
        if (!token.matches("[A-Za-z0-9_-]{43}")) throw unavailable();
        var session = interviews.findByShareDigest(digest(token)).orElseThrow(this::unavailable);
        if (!"COMPLETED".equals(session.getStatus()) || session.getShareExpiresAt() == null
                || !session.getShareExpiresAt().isAfter(Instant.now())) throw unavailable();
        var items = questions.findByInterviewOrderByDisplayOrderAsc(session);
        return Map.of("interview", session, "questions", items,
                "referenceAnswers", InterviewService.referenceAnswers(session, items));
    }

    private Interview owned(Long id, String username) {
        var interview = interviews.lockById(id).orElseThrow();
        if (!interview.getUser().getUsername().equals(username)) throw new AccessDeniedException("Not your interview");
        return interview;
    }

    private NoSuchElementException unavailable() {
        return new NoSuchElementException("This share link is unavailable or expired");
    }

    private String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
