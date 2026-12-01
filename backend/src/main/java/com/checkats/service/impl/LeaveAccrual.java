package com.checkats.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Monthly leave credit: a user of a role gets the leave type's days-per-month credited at the start of every month,
 * from the month they joined (or January) up to the month in question. Unused days move into the next year up to the
 * leave type's carry-forward limit.
 */
final class LeaveAccrual {

    private LeaveAccrual() {
    }

    /** Months of {@code year} credited by the end of {@code throughMonth} (1-12) for someone who joined on the date. */
    static int creditedMonths(LocalDate joiningDate, int year, int throughMonth) {
        if (joiningDate.getYear() > year) {
            return 0;
        }
        int firstMonth = joiningDate.getYear() == year ? joiningDate.getMonthValue() : 1;
        return Math.max(0, Math.min(throughMonth, 12) - firstMonth + 1);
    }

    /** Days credited by the end of {@code throughMonth}. */
    static BigDecimal credited(BigDecimal perMonth, LocalDate joiningDate, int year, int throughMonth) {
        return perMonth.multiply(BigDecimal.valueOf(creditedMonths(joiningDate, year, throughMonth)));
    }

    /**
     * Unused days carried into {@code year}: walking from {@code firstYear}, each year's full credit plus what was carried
     * in, minus what was used, capped at {@code cap} (and never below zero).
     *
     * @param firstYear  first year the leave type counted for the user (the later of joining and the type's creation)
     * @param usedByYear approved days per year
     */
    static BigDecimal carriedInto(BigDecimal perMonth, BigDecimal cap, LocalDate joiningDate, int firstYear, int year,
                                  Map<Integer, BigDecimal> usedByYear) {
        if (cap.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal carry = BigDecimal.ZERO;
        for (int y = Math.max(firstYear, joiningDate.getYear()); y < year; y++) {
            BigDecimal unused = credited(perMonth, joiningDate, y, 12).add(carry)
                    .subtract(usedByYear.getOrDefault(y, BigDecimal.ZERO));
            carry = unused.max(BigDecimal.ZERO).min(cap);
        }
        return carry;
    }

    /** Months whose credit has reached the user by {@code today}: all of a past year, none of a future one. */
    static int monthsSoFar(int year, LocalDate today) {
        if (year < today.getYear()) {
            return 12;
        }
        return year > today.getYear() ? 0 : today.getMonthValue();
    }
}
