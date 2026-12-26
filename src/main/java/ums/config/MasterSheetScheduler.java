package ums.config;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ums.service.MasterSheetSyncService;

/**
 * Pulls the unit's master Google Sheet into the members a minute after the app starts and then every
 * ums.master-sheet.interval (default 10 minutes). Scheduling is switched on by DutyAllotScheduler (@EnableScheduling).
 */
@Component
public class MasterSheetScheduler {

    private final MasterSheetSyncService service;

    public MasterSheetScheduler(MasterSheetSyncService service) {
        this.service = service;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "${ums.master-sheet.interval:PT10M}")
    public void sync() {
        if (service.isEnabled()) service.sync();
    }
}
