package com.checkats.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Security security, Admin admin, Cors cors, Storage storage, Attendance attendance) {

    public record Security(String jwtSecret, long jwtExpirationMinutes, String defaultPassword) {
    }

    public record Admin(String fullName, String mobile, String password) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    /** @param uploadDir directory for uploaded files such as leave attachments; created on first upload */
    public record Storage(String uploadDir) {
    }

    /**
     * @param zone      time zone that decides "today" for check-in and marking
     * @param lateAfter a check-in after this local time is recorded as LATE
     */
    public record Attendance(ZoneId zone, LocalTime lateAfter) {
    }
}
