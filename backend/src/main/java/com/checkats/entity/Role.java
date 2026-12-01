package com.checkats.entity;

import com.checkats.entity.enums.RoleCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A role sets a user's rank and carries their permissions. Every user has exactly one role.
 */
@Getter
@Setter
@Entity
@Table(name = "roles")
public class Role extends BaseEntity {

    /** Unique, upper-case. */
    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(length = 500)
    private String description;

    /** 1 is the highest (Admin); a smaller level outranks a larger one. */
    @Column(nullable = false)
    private int level;

    @Column(name = "requires_department", nullable = false)
    private boolean requiresDepartment = true;

    /** At most one active user with this role per department (e.g. HOD). */
    @Column(name = "one_per_department", nullable = false)
    private boolean onePerDepartment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoleCategory category;

    /** Inactive roles cannot be assigned; users who already have them keep them. */
    @Column(nullable = false)
    private boolean active = true;

    /** Locked role (ADMIN): cannot be edited, assigned or deleted, and always holds every permission. */
    @Column(nullable = false, updatable = false)
    private boolean system;

    public boolean outranks(Role other) {
        return level < other.level;
    }
}
