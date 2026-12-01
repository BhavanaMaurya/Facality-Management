package com.checkats.controller;

import com.checkats.dto.request.CreateUserRequest;
import com.checkats.dto.request.ResetPasswordRequest;
import com.checkats.dto.request.UpdateStatusRequest;
import com.checkats.dto.request.UpdateUserRequest;
import com.checkats.dto.response.MessageResponse;
import com.checkats.dto.response.PageResponse;
import com.checkats.dto.response.UserResponse;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.security.AuthUser;
import com.checkats.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public PageResponse<UserResponse> list(@AuthenticationPrincipal AuthUser actor,
                                           @RequestParam(required = false) Long roleId,
                                           @RequestParam(required = false) RoleCategory category,
                                           @RequestParam(required = false) Long departmentId,
                                           @RequestParam(required = false) Boolean active,
                                           @RequestParam(required = false) String search,
                                           @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC)
                                           Pageable pageable) {
        return userService.list(actor, roleId, category, departmentId, active, search, pageable);
    }

    @GetMapping("/{id}")
    public UserResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        return userService.get(actor, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@AuthenticationPrincipal AuthUser actor, @Valid @RequestBody CreateUserRequest request) {
        return userService.create(actor, request);
    }

    @PutMapping("/{id}")
    public UserResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                               @Valid @RequestBody UpdateUserRequest request) {
        return userService.update(actor, id, request);
    }

    @PatchMapping("/{id}/status")
    public UserResponse setStatus(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                  @Valid @RequestBody UpdateStatusRequest request) {
        return userService.setStatus(actor, id, request.active());
    }

    @PostMapping("/{id}/reset-password")
    public MessageResponse resetPassword(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                         @Valid @RequestBody ResetPasswordRequest request) {
        return userService.resetPassword(actor, id, request.password());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        userService.delete(actor, id);
    }
}
