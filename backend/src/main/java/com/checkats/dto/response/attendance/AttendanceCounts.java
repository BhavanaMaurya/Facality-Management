package com.checkats.dto.response.attendance;

import com.checkats.entity.enums.AttendanceStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * Day counts per status. {@code percentage} = (present + late) / (present + late + absent) × 100, one decimal;
 * leave days are left out, and it is null when nothing counts yet.
 */
public record AttendanceCounts(long present, long late, long absent, long onLeave, long recorded, BigDecimal percentage) {

    public static final AttendanceCounts EMPTY = of(Map.of());

    public static AttendanceCounts of(Map<AttendanceStatus, Long> counts) {
        long present = counts.getOrDefault(AttendanceStatus.PRESENT, 0L);
        long late = counts.getOrDefault(AttendanceStatus.LATE, 0L);
        long absent = counts.getOrDefault(AttendanceStatus.ABSENT, 0L);
        long onLeave = counts.getOrDefault(AttendanceStatus.ON_LEAVE, 0L);
        long counted = present + late + absent;
        BigDecimal percentage = counted == 0 ? null
                : BigDecimal.valueOf((present + late) * 100L).divide(BigDecimal.valueOf(counted), 1, RoundingMode.HALF_UP);
        return new AttendanceCounts(present, late, absent, onLeave, counted + onLeave, percentage);
    }
}
