package com.checkats.service.impl;

import com.checkats.config.AppProperties;
import com.checkats.dto.request.ChangePasswordRequest;
import com.checkats.dto.request.LoginRequest;
import com.checkats.dto.response.AuthResponse;
import com.checkats.dto.response.ProfileResponse;
import com.checkats.entity.User;
import com.checkats.exception.ApiException;
import com.checkats.mapper.UserMapper;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.security.JwtService;
import com.checkats.service.AuthService;
import com.checkats.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PermissionService permissionService;
    private final AppProperties properties;

    @Override
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByMobile(request.mobile().trim())
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                        "Invalid mobile number or password"));
        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_DEACTIVATED",
                    "Your account is deactivated. Please contact your HOD or administrator.");
        }
        user.setLastLoginAt(Instant.now());
        return buildAuthResponse(user);
    }

    @Override
    public AuthResponse changePassword(AuthUser actor, ChangePasswordRequest request) {
        User user = loadUser(actor.id());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw ApiException.badRequest("New password and confirm password do not match");
        }
        if (request.newPassword().equals(request.currentPassword())) {
            throw ApiException.badRequest("New password must be different from the current password");
        }
        if (request.newPassword().equals(properties.security().defaultPassword())) {
            throw ApiException.badRequest("New password cannot be the default password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        // Invalidates every token issued before now; the response carries a fresh one.
        user.setPasswordChangedAt(Instant.now().truncatedTo(ChronoUnit.MILLIS));
        return buildAuthResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileResponse me(AuthUser actor) {
        User user = loadUser(actor.id());
        return new ProfileResponse(UserMapper.toResponse(user), List.copyOf(permissionService.permissionsOf(user.getRole())));
    }

    private User loadUser(Long id) {
        return userRepository.findDetailedById(id)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private AuthResponse buildAuthResponse(User user) {
        JwtService.IssuedToken token = jwtService.issue(user);
        return new AuthResponse(
                token.value(),
                "Bearer",
                token.expiresAt(),
                user.isMustChangePassword(),
                UserMapper.toResponse(user),
                List.copyOf(permissionService.permissionsOf(user.getRole())));
    }
}
