package com.example.B1_SS20_IT211.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/protected")
public class ProtectedController {

    @GetMapping("/test")
    public Object getProtectedData(Authentication authentication) {
        return new Object() {
            public final String message = "This is a protected endpoint";
            public final String username = authentication != null ? authentication.getName() : "Unknown";
            public final Object roles = authentication != null ?
                authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .collect(Collectors.toList())
                : null;
            public final String accessLevel = "Authenticated User";
        };
    }

    @GetMapping("/admin")
    public Object getAdminData(Authentication authentication) {
        return new Object() {
            public final String message = "This is an admin-only endpoint";
            public final String username = authentication != null ? authentication.getName() : "Unknown";
            public final String role = "ADMIN";
            public final String description = "Only users with ADMIN role can access this endpoint";
        };
    }
}

