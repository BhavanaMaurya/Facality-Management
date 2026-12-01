package com.checkats.service;

import com.checkats.dto.request.CreateUserRequest;
import com.checkats.dto.request.UpdateUserRequest;
import com.checkats.dto.response.MessageResponse;
import com.checkats.dto.response.PageResponse;
import com.checkats.dto.response.UserResponse;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.security.AuthUser;
import org.springframework.data.domain.Pageable;

public interface UserService {

    PageResponse<UserResponse> list(AuthUser actor, Long roleId, RoleCategory category, Long departmentId, Boolean active,
                                    String search, Pageable pageable);

    UserResponse get(AuthUser actor, Long id);

    UserResponse create(AuthUser actor, CreateUserRequest request);

    UserResponse update(AuthUser actor, Long id, UpdateUserRequest request);

    UserResponse setStatus(AuthUser actor, Long id, boolean active);

    MessageResponse resetPassword(AuthUser actor, Long id, String password);

    void delete(AuthUser actor, Long id);
}
