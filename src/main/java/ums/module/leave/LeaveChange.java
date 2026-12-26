package ums.module.leave;

import java.time.LocalDate;

/**
 * Published (after the transaction commits) when the days a member is away on approved leave change: a leave
 * approved, extended, cancelled after approval, or cut short by an early joining. from..to are the days affected.
 * DutyAllotScheduler listens and refreshes today's and tomorrow's allotment and parade state at once, instead of
 * waiting for its next run.
 */
public record LeaveChange(Long userId, LocalDate from, LocalDate to) {

    /** Whether any affected day falls in [first, last]. */
    public boolean touches(LocalDate first, LocalDate last) {
        return from != null && to != null && !from.isAfter(last) && !to.isBefore(first);
    }
}
