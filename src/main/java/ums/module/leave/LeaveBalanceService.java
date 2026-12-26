package ums.module.leave;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.leave.LeaveApplication.Status;
import ums.module.leave.LeaveApplication.Type;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Leave balance: only what an administrator sets (menu "leave-balance" EDIT) per leave type, nothing assumed. A type
 * with days per year has an entitlement; its used leave is the approved days of that type in the calendar year
 * (leave over two years counts in each by its days), pending is what still waits for approval. With enforce on, an
 * application, its approval and an extension are refused when they would go past the entitlement. Types without
 * days are not limited and not counted.
 */
@Service
public class LeaveBalanceService {

    /** Most days that can be set for one type in a year. */
    public static final int MAX_DAYS_PER_YEAR = 366;

    private static final EnumSet<Status> USED = EnumSet.of(Status.APPROVED);
    private static final EnumSet<Status> WAITING = EnumSet.of(Status.PENDING);

    @Autowired
    private LeaveEntitlementRepository entitlements;
    @Autowired
    private LeaveApplicationRepository applications;

    /** One leave type for a member and year. entitled null = not limited (remaining null too). */
    public record Balance(Type type, Integer entitled, boolean enforce, long used, long pending) {
        public Long getRemaining() { return entitled == null ? null : entitled - used; }
        public boolean isSet() { return entitled != null; }
    }

    /** The entitlement row of each type (missing types: none). */
    @Transactional(readOnly = true)
    public Map<Type, LeaveEntitlement> rules() {
        Map<Type, LeaveEntitlement> out = new EnumMap<>(Type.class);
        entitlements.findAll().forEach(e -> out.put(e.getLeaveType(), e));
        return out;
    }

    @Transactional(readOnly = true)
    public boolean anySet() {
        return rules().values().stream().anyMatch(e -> e.getDaysPerYear() != null);
    }

    /** Every type's balance for the member in the year. */
    @Transactional(readOnly = true)
    public List<Balance> balances(Long userId, int year) {
        Map<Type, LeaveEntitlement> rules = rules();
        LocalDate first = LocalDate.of(year, 1, 1), last = LocalDate.of(year, 12, 31);
        Map<Type, Long> used = days(userId, USED, first, last, null, year);
        Map<Type, Long> pending = days(userId, WAITING, first, last, null, year);
        List<Balance> out = new ArrayList<>();
        for (Type t : Type.values()) {
            LeaveEntitlement e = rules.get(t);
            out.add(new Balance(t, e == null ? null : e.getDaysPerYear(), e != null && e.isEnforce(),
                    used.getOrDefault(t, 0L), pending.getOrDefault(t, 0L)));
        }
        return out;
    }

    /**
     * Null when the member may take the days from..to of the type, else why not: only an enforced entitlement
     * refuses. ignoreLeaveId: an application not to count as pending (the one being approved).
     */
    @Transactional(readOnly = true)
    public String check(Long userId, Type type, LocalDate from, LocalDate to, Long ignoreLeaveId) {
        if (type == null || from == null || to == null || to.isBefore(from)) return null;
        LeaveEntitlement e = entitlements.findByLeaveType(type).orElse(null);
        if (e == null || !e.isEnforce() || e.getDaysPerYear() == null) return null;
        for (int year = from.getYear(); year <= to.getYear(); year++) {
            long asked = daysIn(from, to, year);
            if (asked == 0) continue;
            LocalDate first = LocalDate.of(year, 1, 1), last = LocalDate.of(year, 12, 31);
            long used = days(userId, USED, first, last, ignoreLeaveId, year).getOrDefault(type, 0L);
            long pending = days(userId, WAITING, first, last, ignoreLeaveId, year).getOrDefault(type, 0L);
            long left = e.getDaysPerYear() - used - pending;
            if (asked > left) {
                return type.getLabel() + " " + year + ": " + asked + (asked == 1 ? " day" : " days") + " asked, but only "
                        + Math.max(0, left) + " of " + e.getDaysPerYear() + " left (" + used + " used"
                        + (pending > 0 ? ", " + pending + " waiting for approval" : "") + ").";
            }
        }
        return null;
    }

    /**
     * Saves the entitlements: days per type ("" = not limited) and enforce. Returns an error or null; nothing is
     * saved on an error.
     */
    @Transactional
    public String save(Map<Type, String> days, Set<Type> enforce, String byName) {
        Map<Type, Integer> parsed = new EnumMap<>(Type.class);
        for (Type t : Type.values()) {
            String v = days.get(t);
            if (v == null || v.isBlank()) {
                parsed.put(t, null);
                continue;
            }
            int n;
            try {
                n = Integer.parseInt(v.trim());
            } catch (NumberFormatException ex) {
                return t.getLabel() + ": the days must be a whole number.";
            }
            if (n < 0 || n > MAX_DAYS_PER_YEAR) return t.getLabel() + ": the days must be 0 to " + MAX_DAYS_PER_YEAR + ".";
            parsed.put(t, n);
        }
        for (Type t : Type.values()) {
            if (enforce.contains(t) && parsed.get(t) == null) {
                return t.getLabel() + ": set the days before turning on 'Refuse beyond it'.";
            }
        }
        Map<Type, LeaveEntitlement> rules = rules();
        LocalDateTime now = LocalDateTime.now();
        for (Type t : Type.values()) {
            LeaveEntitlement e = rules.get(t);
            Integer d = parsed.get(t);
            boolean enf = enforce.contains(t);
            if (e == null) {
                if (d == null) continue; // nothing set, nothing to keep
                e = new LeaveEntitlement();
                e.setLeaveType(t);
            } else if (Objects.equals(e.getDaysPerYear(), d) && e.isEnforce() == enf) {
                continue; // unchanged
            }
            e.setDaysPerYear(d);
            e.setEnforce(enf);
            e.setUpdatedByName(byName);
            e.setUpdatedAt(now);
            entitlements.save(e);
        }
        return null;
    }

    /** Days per type of the member's applications (statuses) inside [first, last] of the year. */
    private Map<Type, Long> days(Long userId, Collection<Status> statuses, LocalDate first, LocalDate last,
                                 Long ignoreLeaveId, int year) {
        Map<Type, Long> out = new EnumMap<>(Type.class);
        for (LeaveApplication l : applications.findByUserIdAndStatusInAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByFromDateAsc(
                userId, statuses, last, first)) {
            if (ignoreLeaveId != null && ignoreLeaveId.equals(l.getId())) continue;
            out.merge(l.getLeaveType(), daysIn(l.getFromDate(), l.getToDate(), year), Long::sum);
        }
        return out;
    }

    /** Days of from..to (both included) that fall in the year. */
    public static long daysIn(LocalDate from, LocalDate to, int year) {
        LocalDate a = from.getYear() < year ? LocalDate.of(year, 1, 1) : from;
        LocalDate b = to.getYear() > year ? LocalDate.of(year, 12, 31) : to;
        return a.getYear() != year || b.isBefore(a) ? 0 : b.toEpochDay() - a.toEpochDay() + 1;
    }
}
