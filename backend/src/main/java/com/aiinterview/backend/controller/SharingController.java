package com.aiinterview.backend.controller;

import com.aiinterview.backend.service.SharingService;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import java.security.Principal;
import java.util.Map;

@RestController
@lombok.RequiredArgsConstructor
public class SharingController {
    private final SharingService sharing;

    @PostMapping("/api/interviews/{id}/share")
    public SharingService.Link create(@PathVariable Long id, Principal principal) {
        return sharing.create(id, principal.getName());
    }

    @DeleteMapping("/api/interviews/{id}/share")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable Long id, Principal principal) {
        sharing.revoke(id, principal.getName());
    }

    @GetMapping("/api/shared/{token}")
    public ResponseEntity<Map<String, Object>> report(@PathVariable String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sharing.report(token));
    }
}
