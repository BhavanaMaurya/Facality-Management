package com.checkats.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class TimeConfig {

    /** The institution's clock: "today" for attendance is decided in {@code app.attendance.zone}. */
    @Bean
    public Clock clock(AppProperties properties) {
        return Clock.system(properties.attendance().zone());
    }
}
