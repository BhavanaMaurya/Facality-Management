package com.checkats.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AttendanceStatus {
    PRESENT("P", "Present"),
    ABSENT("A", "Absent"),
    /** Present, but arrived after the configured time (staff check-in) or marked late. */
    LATE("L", "Late"),
    /** From approved leave, or marked by hand. Not counted against the attendance percentage. */
    ON_LEAVE("LV", "On leave");

    /** Short code for monthly grids and exports. */
    private final String code;
    private final String label;

    /** Counts as attended in the attendance percentage. */
    public boolean attended() {
        return this == PRESENT || this == LATE;
    }
}
