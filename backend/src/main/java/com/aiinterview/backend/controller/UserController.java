package com.aiinterview.backend.controller;

import com.aiinterview.backend.dto.UserProfileResponse;
import com.aiinterview.backend.entity.User;
import com.aiinterview.backend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private com.aiinterview.backend.service.RoleCatalog roleCatalog;

    @GetMapping("/companies")
    public java.util.List<com.aiinterview.backend.service.RoleCatalog.Company> companies() {
        return roleCatalog.companies();
    }

    private User getAuthenticatedUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userService.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found in database"));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getCurrentUser() {
        User user = getAuthenticatedUser();
        return ResponseEntity.ok(UserProfileResponse.from(user));
    }

    @PutMapping("/company")
    public ResponseEntity<?> updateTargetCompany(@RequestBody Map<String, String> request) {
        String company = request.get("company");
        String role = request.get("role");
        roleCatalog.requireRole(company, role);

        User user = getAuthenticatedUser();
        user.setTargetCompany(company.trim());
        user.setTargetRole(role);
        User saved = userService.save(user);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Target company and role updated successfully");
        response.put("targetCompany", saved.getTargetCompany());
        response.put("targetRole", saved.getTargetRole());
        response.put("user", UserProfileResponse.from(saved));
        return ResponseEntity.ok(response);
    }
}
