package com.aiinterview.backend.controller;

import com.aiinterview.backend.service.HostedCompiler;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/coding")
@lombok.RequiredArgsConstructor
public class CodingController {
    private final HostedCompiler compiler;
    record Submission(String language, String code, String input, boolean consent) {}

    @PostMapping("/run")
    public ResponseEntity<?> run(@RequestBody Submission submission) {
        if (!submission.consent()) throw new IllegalArgumentException("Confirm sending this code to the hosted compiler first.");
        try {
            return ResponseEntity.ok(compiler.run(submission.language(), submission.code(), submission.input()));
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(java.util.Map.of("error", e.getReason()));
        }
    }
}
