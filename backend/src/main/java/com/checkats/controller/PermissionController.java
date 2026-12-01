package com.checkats.controller;

import com.checkats.dto.response.PermissionModuleResponse;
import com.checkats.security.AuthUser;
import com.checkats.service.RoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/permissions")
@RequiredArgsConstructor
public class PermissionController {

    private final RoleService roleService;

    /** The permission catalogue grouped by module, for the role permissions screen. */
    @GetMapping
    public List<PermissionModuleResponse> catalogue(@AuthenticationPrincipal AuthUser actor) {
        return roleService.catalogue(actor);
    }
}
