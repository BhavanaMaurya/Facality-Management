package com.checkats.dto.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * Month by month account of one leave type for one user and year.
 *
 * @param carriedForward days brought in from last year (opening balance)
 */
public record LeaveLedgerResponse(
        Long userId,
        Long leaveTypeId,
        String leaveTypeCode,
        String leaveTypeName,
        boolean paid,
        int year,
        BigDecimal perMonth,
        BigDecimal carriedForward,
        List<Month> months
) {

    /**
     * Leave days are counted in the month they fall in.
     *
     * @param credited days credited at the start of the month
     * @param taken    approved days falling in the month
     * @param pending  days waiting for approval falling in the month
     * @param balance  running balance at the end of the month (pending counted as taken); null for unpaid types
     */
    public record Month(int month, BigDecimal credited, BigDecimal taken, BigDecimal pending, BigDecimal balance) {
    }
}
