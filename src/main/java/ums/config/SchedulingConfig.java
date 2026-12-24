package ums.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on @Scheduled jobs (UnitTaskService.alertOverdue: hourly overdue task alerts). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
