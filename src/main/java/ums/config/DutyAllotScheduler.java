package ums.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ums.service.DutyAllotService;
import ums.service.DutyAllotService.AllotResult;
import ums.service.ParadeSyncService;

import java.time.LocalDate;

/**
 * The automatic duty allotment: when the app starts, just after midnight and at 18:00, today's and tomorrow's
 * duties are filled (members gone on leave are taken off and replaced; what is already allotted is kept), and their
 * parade state is updated from it (ParadeSyncService). Nothing happens until the duty requirements are set.
 */
@Component
@EnableScheduling
public class DutyAllotScheduler implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DutyAllotScheduler.class);
    private static final String BY = "Automatic";

    private final DutyAllotService service;
    private final ParadeSyncService paradeSync;

    public DutyAllotScheduler(DutyAllotService service, ParadeSyncService paradeSync) {
        this.service = service;
        this.paradeSync = paradeSync;
    }

    @Override
    public void run(ApplicationArguments args) {
        allot();
    }

    @Scheduled(cron = "0 5 0,18 * * *")
    public void allot() {
        try {
            if (!service.hasRequirements()) return;
            LocalDate today = LocalDate.now();
            for (LocalDate d : new LocalDate[]{today, today.plusDays(1)}) {
                AllotResult r = service.autoAllot(d, false, BY);
                if (r.added() > 0 || r.removed() > 0 || !r.shortages().isEmpty()) {
                    LOG.info("Duty allotment {}: {} allotted, {} taken off, short: {}", d, r.added(), r.removed(), r.shortages());
                }
                try {
                    if (paradeSync.sync(d, BY + " (duty allotment)")) LOG.info("Parade state {} updated from the duty allotment", d);
                } catch (RuntimeException ex) {
                    LOG.warn("Parade state {} not updated from the duty allotment: {}", d, ex.getMessage(), ex);
                }
            }
        } catch (RuntimeException ex) {
            // never stop the app over the allotment; it can still be run from the page
            LOG.warn("Duty allotment failed: {}", ex.getMessage(), ex);
        }
    }
}
