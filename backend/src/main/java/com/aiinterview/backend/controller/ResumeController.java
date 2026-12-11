package com.aiinterview.backend.controller;

import com.aiinterview.backend.entity.Resume;
import com.aiinterview.backend.entity.User;
import com.aiinterview.backend.service.ResumeService;
import com.aiinterview.backend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    @Autowired
    private ResumeService resumeService;

    @Autowired
    private UserService userService;

    @Autowired
    private com.aiinterview.backend.service.RoleCatalog roleCatalog;

    @GetMapping("/role-match")
    public com.aiinterview.backend.service.RoleCatalog.Match roleMatch() {
        User user = getAuthenticatedUser();
        String resume = resumeService.getLatestResume(user).map(Resume::getExtractedText).orElse(null);
        if (!ResumeService.hasReadableText(resume)) {
            throw new IllegalArgumentException("Upload a readable PDF, Word DOCX, or TXT file to check role skills.");
        }
        return roleCatalog.match(user.getTargetCompany(), user.getTargetRole(), resume);
    }

    private User getAuthenticatedUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userService.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found in database"));
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadResume(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            Map<String, String> err = new HashMap<>();
            err.put("error", "Please select a file to upload");
            return ResponseEntity.badRequest().body(err);
        }

        try {
            User user = getAuthenticatedUser();
            Resume resume = resumeService.saveResume(file, user);
            
            Map<String, Object> response = new HashMap<>();
            response.put("message", "Resume uploaded and processed successfully");
            response.put("resumeId", resume.getId());
            response.put("fileName", resume.getFileName());
            response.put("extractedTextPreview", resume.getExtractedText().substring(0, Math.min(resume.getExtractedText().length(), 200)));
            
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            Map<String, String> err = new HashMap<>();
            err.put("error", "Resume could not be saved. The previous resume is still available.");
            return ResponseEntity.internalServerError().body(err);
        }
    }

    @GetMapping("/latest")
    public ResponseEntity<?> getLatestResume() {
        try {
            User user = getAuthenticatedUser();
            return resumeService.getLatestResume(user)
                    .map(ResponseEntity::ok)
                    .orElse(ResponseEntity.noContent().build());
        } catch (Exception e) {
            Map<String, String> err = new HashMap<>();
            err.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(err);
        }
    }
}
