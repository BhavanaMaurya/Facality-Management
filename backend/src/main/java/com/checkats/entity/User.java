package com.checkats.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    /** Login identifier. */
    @Column(nullable = false, unique = true, length = 10)
    private String mobile;

    @Column(unique = true, length = 150)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    /** Required when the role requires a department; null for ADMIN. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(nullable = false)
    private boolean active = true;

    /** Leave is credited month by month from this date's month. */
    @Column(name = "joining_date", nullable = false)
    private LocalDate joiningDate;

    /** True after the account is created or its password is reset, until the user sets their own password. */
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = true;

    /** Stored with millisecond precision; tokens carry it as a version claim (see JwtService). */
    @Column(name = "password_changed_at")
    private Instant passwordChangedAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "created_by")
    private Long createdBy;
}
