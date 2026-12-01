package com.checkats.dto.response;

import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;

import java.util.List;

/**
 * One module of the permission catalogue.
 *
 * @param available false for modules of later phases
 */
public record PermissionModuleResponse(
        PermissionModule module,
        String label,
        boolean available,
        List<Item> scopes,
        List<Item> actions
) {

    /**
     * @param scopeLevel    set for scope permissions
     * @param requiresScope set for actions that need one specific scope
     */
    public record Item(Permission code, PermissionScope scopeLevel, Permission requiresScope, String description) {
    }
}
