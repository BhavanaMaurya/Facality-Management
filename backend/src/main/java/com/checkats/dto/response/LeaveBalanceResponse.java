package com.checkats.dto.response;

import java.math.BigDecimal;

/**
 * Paid leave is credited every month (see {@code perMonth}); unpaid leave (Loss of pay) is unlimited and needs no
 * balance.
 *
 * @param perMonth        days credited each month for the user's role; zero for unpaid types
 * @param carriedForward  unused days brought in from last year (paid types with a carry-forward limit)
 * @param quota           days credited over the whole year (from the joining month when the user joined that year)
 * @param credited        days credited so far: up to the current month this year, the whole year for past years
 * @param used            approved days
 * @param pending         days waiting for approval
 * @param available       carriedForward + credited - used - pending (never below zero); null when {@code unlimited}
 * @param unlimited       unpaid leave that can be taken without a balance
 * @param useBeforeUnpaid this paid type must be used up before unpaid leave can be taken
 */
public record LeaveBalanceResponse(
        Long leaveTypeId,
        String leaveTypeCode,
        String leaveTypeName,
        boolean paid,
        int year,
        BigDecimal perMonth,
        BigDecimal carriedForward,
        BigDecimal quota,
        BigDecimal credited,
        BigDecimal used,
        BigDecimal pending,
        BigDecimal available,
        boolean unlimited,
        boolean useBeforeUnpaid
) {
}
