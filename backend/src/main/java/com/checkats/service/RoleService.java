package com.checkats.service;

import com.checkats.dto.request.RoleRequest;
import com.checkats.dto.response.PermissionModuleResponse;
import com.checkats.dto.response.RolePermissionsResponse;
import com.checkats.dto.response.RoleResponse;
import com.checkats.dto.response.RoleSummaryResponse;
import com.checkats.security.AuthUser;

import java.util.List;

public interface RoleService {

    List<PermissionModuleResponse> catalogue(AuthUser actor);

    List<RoleResponse> list(AuthUser actor, Boolean active);

    /** Active roles ranked below the caller, for the user form. */
    List<RoleSummaryResponse> assignable(AuthUser actor);

    RoleResponse get(AuthUser actor, Long id);

    RoleResponse create(AuthUser actor, RoleRequest request);

    RoleResponse update(AuthUser actor, Long id, RoleRequest request);

    /** Replaces the role's permissions, adding implied lower scopes. */
    RolePermissionsResponse setPermissions(AuthUser actor, Long id, List<String> permissions);

    RoleResponse setStatus(AuthUser actor, Long id, boolean active);

    void delete(AuthUser actor, Long id);
}
