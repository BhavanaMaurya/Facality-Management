package com.checkats.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@Entity
@Table(name = "leave_types")
public class LeaveType extends BaseEntity {

    /** Unique, upper-case. */
    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(length = 500)
    private String description;

    /** Unpaid leave will feed salary deductions (Phase 7). */
    @Column(nullable = false)
    private boolean paid = true;

    /** Paid types: unused days that move into the next year, at most this many (0 = reset every January). */
    @Column(name = "carry_forward_max", nullable = false, precision = 5, scale = 1)
    private BigDecimal carryForwardMax = BigDecimal.ZERO;

    /** Paid types that must be used up before unpaid leave (Loss of pay) can be taken. */
    @Column(name = "use_before_unpaid", nullable = false)
    private boolean useBeforeUnpaid;

    /** Inactive types cannot be applied for; existing requests keep them. */
    @Column(nullable = false)
    private boolean active = true;

    /**
     * Days credited each month, by role id. A role without an entry cannot take this paid leave. Unpaid types have no
     * entries: every role may take them without a balance (Loss of pay).
     */
    @ElementCollection
    @CollectionTable(name = "leave_type_quotas", joinColumns = @JoinColumn(name = "leave_type_id"))
    @MapKeyColumn(name = "role_id")
    @Column(name = "days_per_month", nullable = false, precision = 5, scale = 1)
    private Map<Long, BigDecimal> quotas = new HashMap<>();

    /** Days credited per month to users of the role; zero when the role cannot take this paid leave. */
    public BigDecimal monthlyCreditFor(Role role) {
        return quotas.getOrDefault(role.getId(), BigDecimal.ZERO);
    }
}
