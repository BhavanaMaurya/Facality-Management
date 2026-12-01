package com.checkats.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record LeaveTypeResponse(
        Long id,
        String code,
        String name,
        String description,
        boolean paid,
        BigDecimal carryForwardMax,
        boolean useBeforeUnpaid,
        boolean active,
        List<Quota> quotas,
        Instant createdAt
) {

    public record Quota(Long roleId, String roleName, int roleLevel, BigDecimal days) {
    }
}
