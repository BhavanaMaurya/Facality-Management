package com.checkats.dto.response;

import com.checkats.entity.enums.LeaveStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record LeaveRequestResponse(
        Long id,
        Applicant applicant,
        Long leaveTypeId,
        String leaveTypeCode,
        String leaveTypeName,
        LocalDate fromDate,
        LocalDate toDate,
        boolean halfDay,
        BigDecimal days,
        String reason,
        /** Original file name; null when there is no attachment. */
        String attachmentName,
        LeaveStatus status,
        Long decidedById,
        String decidedByName,
        Instant decidedAt,
        String decisionRemark,
        Instant createdAt,
        /** The caller may approve or reject this request now. */
        boolean canDecide,
        /** The caller may cancel this request now. */
        boolean canCancel
) {

    public record Applicant(Long id, String fullName, String roleName, Long departmentId, String departmentName) {
    }
}
