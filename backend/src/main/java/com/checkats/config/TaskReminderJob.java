package com.checkats.config;

import com.checkats.service.TaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Reminds assignees once when their task passes its due date. Runs every morning ({@code TASK_OVERDUE_CRON}) and at
 * start-up, so a restart after the scheduled time does not skip a day.
 */
@Slf4j
@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class TaskReminderJob {

    private final TaskService taskService;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        remind();
    }

    @Scheduled(cron = "${app.tasks.overdue-cron:0 0 8 * * *}", zone = "${app.attendance.zone:Asia/Kolkata}")
    public void remind() {
        try {
            int sent = taskService.remindOverdue();
            if (sent > 0) {
                log.info("Sent {} overdue task reminder(s)", sent);
            }
        } catch (RuntimeException ex) {
            log.error("Overdue task reminders failed", ex);
        }
    }
}
