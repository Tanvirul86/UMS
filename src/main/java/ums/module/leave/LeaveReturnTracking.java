package ums.module.leave;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

/**
 * The first time the app starts with joining tracking (column return_tracked added by ddl-auto=update), leave that
 * was already over is marked as not tracked, so it does not show as overdue: nobody recorded those joinings. Leave
 * that ends yesterday or later is tracked (due back today or later). Only rows never set are touched, so it is
 * harmless on every later start. New applications are always tracked (LeaveService.apply).
 */
@Component
public class LeaveReturnTracking implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(LeaveReturnTracking.class);

    private final LeaveApplicationRepository repository;
    private final TransactionTemplate tx;

    public LeaveReturnTracking(LeaveApplicationRepository repository, TransactionTemplate tx) {
        this.repository = repository;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            Integer n = tx.execute(s -> repository.initReturnTracked(LocalDate.now().minusDays(1)));
            if (n != null && n > 0) LOG.info("Leave: joining tracking set on {} earlier applications", n);
        } catch (RuntimeException ex) {
            // never stop the app over this; untracked rows simply do not show as overdue
            LOG.warn("Leave: could not set joining tracking on earlier applications: {}", ex.getMessage());
        }
    }
}
