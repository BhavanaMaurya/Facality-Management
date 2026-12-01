package com.checkats.entity;

import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionKind;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

/**
 * One entry of the permission catalogue. Seeded by Flyway; never changed at runtime.
 */
@Getter
@Entity
@Immutable
@Table(name = "permissions")
public class PermissionDef {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private Permission code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PermissionModule module;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PermissionKind kind;

    /** Null for actions. */
    @Enumerated(EnumType.STRING)
    @Column(name = "scope_level", length = 20)
    private PermissionScope scopeLevel;

    /** For actions that need one specific scope (e.g. DEPARTMENT_MANAGE needs DEPARTMENT_ALL); otherwise null. */
    @Enumerated(EnumType.STRING)
    @Column(name = "requires_scope", length = 50)
    private Permission requiresScope;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public boolean isScope() {
        return kind == PermissionKind.SCOPE;
    }
}
