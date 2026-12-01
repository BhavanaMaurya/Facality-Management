package com.checkats.service;

import com.checkats.dto.request.ChangePasswordRequest;
import com.checkats.dto.request.LoginRequest;
import com.checkats.dto.response.AuthResponse;
import com.checkats.dto.response.ProfileResponse;
import com.checkats.security.AuthUser;

public interface AuthService {

    AuthResponse login(LoginRequest request);

    AuthResponse changePassword(AuthUser actor, ChangePasswordRequest request);

    ProfileResponse me(AuthUser actor);
}
