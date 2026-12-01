package com.checkats.controller;

import com.checkats.dto.request.RolePermissionsRequest;
import com.checkats.dto.request.RoleRequest;
import com.checkats.dto.request.UpdateStatusRequest;
import com.checkats.dto.response.RolePermissionsResponse;
import com.checkats.dto.response.RoleResponse;
import com.checkats.dto.response.RoleSummaryResponse;
import com.checkats.security.AuthUser;
import com.checkats.service.RoleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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

import java.util.List;

@RestController
@RequestMapping("/api/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    @GetMapping
    public List<RoleResponse> list(@AuthenticationPrincipal AuthUser actor, @RequestParam(required = false) Boolean active) {
        return roleService.list(actor, active);
    }

    @GetMapping("/assignable")
    public List<RoleSummaryResponse> assignable(@AuthenticationPrincipal AuthUser actor) {
        return roleService.assignable(actor);
    }

    @GetMapping("/{id}")
    public RoleResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        return roleService.get(actor, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RoleResponse create(@AuthenticationPrincipal AuthUser actor, @Valid @RequestBody RoleRequest request) {
        return roleService.create(actor, request);
    }

    @PutMapping("/{id}")
    public RoleResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                               @Valid @RequestBody RoleRequest request) {
        return roleService.update(actor, id, request);
    }

    @PutMapping("/{id}/permissions")
    public RolePermissionsResponse setPermissions(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                                  @Valid @RequestBody RolePermissionsRequest request) {
        return roleService.setPermissions(actor, id, request.permissions());
    }

    @PatchMapping("/{id}/status")
    public RoleResponse setStatus(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                  @Valid @RequestBody UpdateStatusRequest request) {
        return roleService.setStatus(actor, id, request.active());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        roleService.delete(actor, id);
    }
}
