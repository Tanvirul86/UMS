package ums.module.dutyallot;

import ums.module.paradestate.ParadeSyncService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import ums.module.dutyallot.DutyAllotService.AllotResult;
import ums.module.leave.LeaveChange;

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

    /**
     * A member's days on approved leave changed (approved, extended, cancelled, cut short by an early joining): when
     * today or tomorrow is affected, run the allotment and parade sync now rather than at the next 00:05 / 18:05.
     * After commit, so the new dates are seen; on its own thread, so it runs in its own transactions like the
     * scheduled run (and the leave request does not wait for it).
     */
    @TransactionalEventListener(fallbackExecution = true)
    public void onLeaveChange(LeaveChange change) {
        LocalDate today = LocalDate.now();
        if (!change.touches(today, today.plusDays(1))) return;
        LOG.info("Leave of user {} changed ({} to {}): refreshing the duty allotment and parade state", change.userId(), change.from(), change.to());
        Thread.ofVirtual().name("duty-allot-leave-change").start(this::allot);
    }

    /** synchronized: the scheduled run and a leave change never allot at the same time. */
    @Scheduled(cron = "0 5 0,18 * * *")
    public synchronized void allot() {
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
