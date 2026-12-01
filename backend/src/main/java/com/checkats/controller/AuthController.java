package com.checkats.controller;

import com.checkats.dto.request.ChangePasswordRequest;
import com.checkats.dto.request.LoginRequest;
import com.checkats.dto.response.AuthResponse;
import com.checkats.dto.response.ProfileResponse;
import com.checkats.security.AuthUser;
import com.checkats.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/change-password")
    public AuthResponse changePassword(@AuthenticationPrincipal AuthUser actor,
                                       @Valid @RequestBody ChangePasswordRequest request) {
        return authService.changePassword(actor, request);
    }

    @GetMapping("/me")
    public ProfileResponse me(@AuthenticationPrincipal AuthUser actor) {
        return authService.me(actor);
    }
}
