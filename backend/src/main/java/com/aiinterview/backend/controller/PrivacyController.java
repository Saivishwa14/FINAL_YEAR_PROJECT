package com.aiinterview.backend.controller;

import com.aiinterview.backend.service.PrivacyService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/me")
@lombok.RequiredArgsConstructor
public class PrivacyController {
    private final PrivacyService privacy;
    record Preferences(Boolean storeRecordings, boolean mediaConsent) {}

    @GetMapping("/privacy")
    public PrivacyService.Settings settings(Principal principal) {
        return privacy.settings(principal.getName());
    }

    @PutMapping("/privacy")
    public PrivacyService.Settings update(@RequestBody Preferences input, Principal principal) {
        return privacy.update(principal.getName(), input.storeRecordings(), input.mediaConsent());
    }

    @PostMapping("/recordings/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recording(@PathVariable Long questionId, @RequestParam("file") MultipartFile file, Principal principal) throws IOException {
        privacy.record(principal.getName(), questionId, file.getContentType(), file.getBytes());
    }

    @GetMapping("/export")
    public Map<String, Object> export(Principal principal) {
        return privacy.export(principal.getName());
    }

    @PostMapping("/session-recordings/{interviewId}/{clipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sessionUpload(@PathVariable Long interviewId, @PathVariable java.util.UUID clipId,
                              @RequestParam("file") MultipartFile file, Principal principal) throws IOException {
        privacy.recordSession(principal.getName(), interviewId, clipId, file.getContentType(), file.getBytes());
    }

    @GetMapping("/session-recordings/interviews/{interviewId}")
    public Object sessionClips(@PathVariable Long interviewId, Principal principal) {
        return privacy.sessionClips(principal.getName(), interviewId);
    }

    @GetMapping("/session-recordings/{clipId}")
    public org.springframework.http.ResponseEntity<byte[]> sessionClip(@PathVariable java.util.UUID clipId, Principal principal) {
        var clip = privacy.sessionClip(principal.getName(), clipId);
        return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .contentType(org.springframework.http.MediaType.parseMediaType(clip.getMimeType())).body(clip.getContents());
    }

    @GetMapping("/session-recordings")
    public Object recordingLibrary(Principal principal) {
        return privacy.recordingLibrary(principal.getName());
    }

    @DeleteMapping("/data")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal principal) {
        privacy.delete(principal.getName());
    }
}
