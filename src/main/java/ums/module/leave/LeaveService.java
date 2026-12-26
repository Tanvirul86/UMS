package ums.module.leave;

import ums.notification.NotificationService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.leave.LeaveApplication.Status;
import ums.module.leave.LeaveApplication.Type;
import ums.module.leave.LeaveEvent.Kind;
import ums.module.leave.LeaveEvent.State;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * Leave applications: a member applies, an approver (Access: leave EDIT) approves or rejects, and the member can
 * cancel while it is still pending. On an approved leave the member can ask for an extension or a cancellation
 * (decided by the same approvers), and the Adjt / Admin (leave-joining EDIT) confirms the joining. Every step is a
 * LeaveEvent (the audit trail); nothing is ever deleted. Approved fromDate..toDate always stays the period the member
 * is away, which Parade State and Duty Allotment read; a change of it publishes a LeaveChange after commit.
 * Permission checks stay in LeaveController; ownership and states are checked here.
 */
@Service
public class LeaveService {

    /** Longest single application, in days. */
    public static final int MAX_DAYS = 120;

    private static final EnumSet<Status> OPEN = EnumSet.of(Status.PENDING, Status.APPROVED);

    @Autowired
    private LeaveApplicationRepository repository;
    @Autowired
    private LeaveEventRepository events;
    @Autowired
    private LeaveBalanceService balance;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private ApplicationEventPublisher publisher;

    private static final java.time.format.DateTimeFormatter NOTE_DAY =
            java.time.format.DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    /** "P/Lve 10 Dec-12 Dec (3 days)" for notifications. */
    private static String describe(LeaveApplication l) {
        return l.getLeaveType().getLabel() + " " + l.getFromDate().format(NOTE_DAY) + "-" + l.getToDate().format(NOTE_DAY)
                + " (" + l.getDays() + (l.getDays() == 1 ? " day)" : " days)");
    }

    /** The applicant / approver: user id, name, rank and army / BA no. */
    public record Actor(Long userId, String name, String rank, String number) {
        /** "Capt Rahim" as written in the history. */
        public String display() {
            return rank == null || rank.isBlank() ? name : rank + " " + name;
        }
    }

    // ------------------------------------------------------------------ application (existing flow)

    @Transactional
    public String apply(Actor actor, Type type, LocalDate from, LocalDate to, String reason, String address, String contact) {
        String why = clean(reason);
        if (type == null || from == null || to == null || why == null) return "Leave type, dates and reason are required.";
        if (from.isBefore(LocalDate.now())) return "The leave cannot start in the past.";
        if (to.isBefore(from)) return "The last day cannot be before the first day.";
        LeaveApplication probe = new LeaveApplication();
        probe.setFromDate(from);
        probe.setToDate(to);
        if (probe.getDays() > MAX_DAYS) return "One application can be at most " + MAX_DAYS + " days.";
        if (why.length() > 500) return "The reason can be at most 500 characters.";
        String addr = clean(address), phone = clean(contact);
        if (addr != null && addr.length() > 300) return "The leave address can be at most 300 characters.";
        if (phone != null && phone.length() > 30) return "The contact number can be at most 30 characters.";
        if (!repository.findByUserIdAndStatusInAndFromDateLessThanEqualAndToDateGreaterThanEqual(actor.userId(), OPEN, to, from).isEmpty()) {
            return "You already have a pending or approved leave on some of these days.";
        }
        String overBalance = balance.check(actor.userId(), type, from, to, null);
        if (overBalance != null) return overBalance;

        LeaveApplication leave = new LeaveApplication();
        leave.setUserId(actor.userId());
        leave.setRequesterName(actor.name());
        leave.setRequesterRank(actor.rank());
        leave.setRequesterNo(actor.number());
        leave.setLeaveType(type);
        leave.setFromDate(from);
        leave.setToDate(to);
        leave.setReason(why);
        leave.setLeaveAddress(addr);
        leave.setContactNo(phone);
        leave.setStatus(Status.PENDING);
        leave.setReturnTracked(true);
        leave.setCreatedAt(LocalDateTime.now());
        repository.save(leave);
        log(leave, Kind.APPLIED, actor, null);
        notificationService.notifyApprovers("leave", actor.userId(), "New leave application",
                leave.getDisplayName() + " · " + describe(leave) + " · " + why, "/leave?tab=pending");
        return null;
    }

    @Transactional
    public String approve(Long id, Actor approver) {
        LeaveApplication leave = repository.lockById(id).orElse(null);
        String problem = decidable(leave, approver);
        if (problem != null) return problem;
        String overBalance = balance.check(leave.getUserId(), leave.getLeaveType(), leave.getFromDate(), leave.getToDate(), leave.getId());
        if (overBalance != null) return "Cannot approve: " + overBalance;
        decide(leave, Status.APPROVED, approver, null);
        leave.setReturnTracked(true);
        repository.save(leave);
        log(leave, Kind.APPROVED, approver, null);
        changed(leave.getUserId(), leave.getFromDate(), leave.getToDate());
        notificationService.notifyUser(leave.getUserId(), "Leave approved",
                describe(leave) + " · approved by " + leave.getDecidedByName(), "/leave?tab=mine");
        return null;
    }

    @Transactional
    public String reject(Long id, Actor approver, String remarks) {
        LeaveApplication leave = repository.lockById(id).orElse(null);
        String problem = decidable(leave, approver);
        if (problem != null) return problem;
        String note = clip(clean(remarks), 500);
        decide(leave, Status.REJECTED, approver, note);
        log(leave, Kind.REJECTED, approver, note);
        notificationService.notifyUser(leave.getUserId(), "Leave rejected",
                describe(leave) + " · rejected by " + leave.getDecidedByName() + (note == null ? "" : " · " + note), "/leave?tab=mine");
        return null;
    }

    /** The member withdraws their own application while it is still pending. */
    @Transactional
    public String cancel(Long id, Actor member) {
        LeaveApplication leave = repository.lockById(id).orElse(null);
        if (leave == null) return "Leave application not found.";
        if (!leave.getUserId().equals(member.userId())) return "You can only cancel your own application.";
        if (leave.getStatus() != Status.PENDING) return "Only a pending application can be cancelled.";
        leave.setStatus(Status.CANCELLED);
        leave.setDecidedAt(LocalDateTime.now());
        repository.save(leave);
        log(leave, Kind.CANCELLED, member, "Withdrawn by the member before approval");
        return null;
    }

    // ------------------------------------------------------------------ requests on approved leave

    /**
     * The member asks to extend their approved leave: returnDate is the new joining date asked for (the new last day
     * is the day before). Only before joining, one open request at a time, within MAX_DAYS in all, not over other
     * leave, and within an enforced balance.
     */
    @Transactional
    public String requestExtension(Long id, Actor member, LocalDate returnDate, String reason) {
        LeaveApplication leave = repository.lockById(id).orElse(null);
        String problem = requestable(leave, member);
        if (problem != null) return problem;
        String why = clean(reason);
        if (returnDate == null || why == null) return "The new return date and the reason are required.";
        if (why.length() > 500) return "The reason can be at most 500 characters.";
        LocalDate newTo = returnDate.minusDays(1);
        problem = extensionProblem(leave, newTo);
        if (problem != null) return problem;

        LeaveEvent e = event(leave, Kind.EXTENSION, member, why);
        e.setState(State.PENDING);
        e.setOldToDate(leave.getToDate());
        e.setNewToDate(newTo);
        events.save(e);
        notificationService.notifyApprovers("leave", member.userId(), "Leave extension request",
                leave.getDisplayName() + " · " + describe(leave) + " · return on " + returnDate.format(NOTE_DAY)
                        + " (+" + e.getExtraDays() + (e.getExtraDays() == 1 ? " day)" : " days)") + " · " + why,
                "/leave?tab=requests");
        return null;
    }

    /** The member asks to cancel an approved leave that has not started yet. */
    @Transactional
    public String requestCancellation(Long id, Actor member, String reason) {
        LeaveApplication leave = repository.lockById(id).orElse(null);
        String problem = requestable(leave, member);
        if (problem != null) return problem;
        String why = clean(reason);
        if (why == null) return "The reason is required.";
        if (why.length() > 500) return "The reason can be at most 500 characters.";
        if (!leave.getFromDate().isAfter(LocalDate.now())) {
            return "The leave has already started. When you are back, the Adjt records your joining (that ends the leave).";
        }
        LeaveEvent e = event(leave, Kind.CANCELLATION, member, why);
        e.setState(State.PENDING);
        events.save(e);
        notificationService.notifyApprovers("leave", member.userId(), "Leave cancellation request",
                leave.getDisplayName() + " · " + describe(leave) + " · " + why, "/leave?tab=requests");
        return null;
    }

    /** The member withdraws their own request while it is still pending. */
    @Transactional
    public String withdrawRequest(Long eventId, Actor member) {
        Long leaveId = eventId == null ? null : events.leaveIdOf(eventId).orElse(null);
        if (leaveId == null || repository.lockById(leaveId).isEmpty()) return "Request not found.";
        LeaveEvent e = events.findById(eventId).orElse(null); // loaded after the lock: the latest state
        if (e == null || !e.isRequest()) return "Request not found.";
        if (!e.getUserId().equals(member.userId())) return "You can only withdraw your own request.";
        if (e.getState() != State.PENDING) return "Only a pending request can be withdrawn.";
        e.setState(State.WITHDRAWN);
        e.setDecidedBy(member.userId());
        e.setDecidedByName(member.display());
        e.setDecidedAt(LocalDateTime.now());
        e.setRemarks("Withdrawn by the member");
        events.save(e);
        return null;
    }

    /** An approver (leave EDIT) approves or rejects an extension / cancellation request; not their own. */
    @Transactional
    public String decideRequest(Long eventId, Actor approver, boolean approve, String remarks) {
        Long leaveId = eventId == null ? null : events.leaveIdOf(eventId).orElse(null);
        LeaveApplication leave = leaveId == null ? null : repository.lockById(leaveId).orElse(null);
        if (leave == null) return "Request not found.";
        LeaveEvent e = events.findById(eventId).orElse(null); // loaded after the lock: the latest state
        if (e == null || !e.isRequest()) return "Request not found.";
        if (e.getState() != State.PENDING) return "This request is already " + e.getState().name().toLowerCase(Locale.ROOT) + ".";
        if (leave.getUserId().equals(approver.userId())) return "You cannot decide a request on your own leave.";
        String note = clip(clean(remarks), 500);

        if (approve) {
            if (leave.getStatus() != Status.APPROVED) return "The leave is no longer approved; reject the request.";
            if (e.getKind() == Kind.EXTENSION) {
                if (leave.isJoined()) return "The member has already joined; reject the request.";
                if (!leave.getToDate().equals(e.getOldToDate())) {
                    return "The leave's dates changed after this request was made; reject it and ask for a new one.";
                }
                String problem = extensionProblem(leave, e.getNewToDate());
                if (problem != null) return "Cannot approve: " + problem;
                LocalDate oldTo = leave.getToDate();
                if (leave.getOriginalToDate() == null) leave.setOriginalToDate(oldTo);
                leave.setToDate(e.getNewToDate());
                repository.save(leave);
                changed(leave.getUserId(), oldTo.plusDays(1), e.getNewToDate());
            } else {
                if (!leave.getFromDate().isAfter(LocalDate.now())) {
                    return "The leave has already started, so it cannot be cancelled; reject the request and record the joining instead.";
                }
                leave.setStatus(Status.CANCELLED);
                repository.save(leave);
                changed(leave.getUserId(), leave.getFromDate(), leave.getToDate());
            }
        }
        e.setState(approve ? State.APPROVED : State.REJECTED);
        e.setDecidedBy(approver.userId());
        e.setDecidedByName(approver.display());
        e.setDecidedAt(LocalDateTime.now());
        e.setRemarks(note);
        events.save(e);

        String what = e.getKind() == Kind.EXTENSION ? "Leave extension" : "Leave cancellation";
        String detail = e.getKind() == Kind.EXTENSION
                ? describe(leave) + (approve ? " · return on " + leave.getExpectedReturn().format(NOTE_DAY) : "")
                : describe(leave);
        notificationService.notifyUser(leave.getUserId(), what + (approve ? " approved" : " rejected"),
                detail + " · " + (approve ? "approved" : "rejected") + " by " + approver.display() + (note == null ? "" : " · " + note),
                "/leave/" + leave.getId());
        return null;
    }

    // ------------------------------------------------------------------ joining

    /**
     * The Adjt / Admin (leave-joining EDIT) confirms the member is back on joinedOn (today or earlier, after the first
     * day of leave). Early: the leave is cut short to the day before. Late: the days late are shown against the
     * expected return. Open requests on the leave are closed.
     */
    @Transactional
    public String confirmJoining(Long id, Actor by, LocalDate joinedOn, String remarks) {
        LeaveApplication leave = repository.lockById(id).orElse(null);
        if (leave == null) return "Leave application not found.";
        if (leave.getStatus() != Status.APPROVED) return "Only an approved leave can be joined from.";
        if (leave.isJoined()) {
            return "The joining was already confirmed on " + leave.getJoinedOn().format(NOTE_DAY) + " by " + leave.getJoinedByName() + ".";
        }
        if (leave.getUserId().equals(by.userId())) return "You cannot confirm your own joining.";
        if (joinedOn == null) return "The joining date is required.";
        LocalDate today = LocalDate.now();
        if (joinedOn.isAfter(today)) return "The joining date cannot be in the future.";
        if (!joinedOn.isAfter(leave.getFromDate())) {
            return "The joining date must be after the first day of leave (" + leave.getFromDate().format(NOTE_DAY) + ").";
        }
        String note = clip(clean(remarks), 300);

        LocalDate oldTo = leave.getToDate();
        boolean early = joinedOn.isBefore(leave.getExpectedReturn());
        if (early) {
            if (leave.getOriginalToDate() == null) leave.setOriginalToDate(oldTo);
            leave.setToDate(joinedOn.minusDays(1));
        }
        leave.setJoinedOn(joinedOn);
        leave.setJoinedBy(by.userId());
        leave.setJoinedByName(by.display());
        leave.setJoinedAt(LocalDateTime.now());
        leave.setJoiningRemarks(note);
        leave.setReturnTracked(true);
        repository.save(leave);

        LocalDateTime now = LocalDateTime.now();
        for (LeaveEvent open : events.findByLeaveIdAndState(leave.getId(), State.PENDING)) {
            open.setState(State.WITHDRAWN);
            open.setDecidedBy(by.userId());
            open.setDecidedByName(by.display());
            open.setDecidedAt(now);
            open.setRemarks("Closed: the member joined on " + joinedOn.format(NOTE_DAY));
            events.save(open);
        }
        long late = leave.getDaysLate();
        LeaveEvent e = event(leave, Kind.JOINING, by,
                early ? "Joined early; leave cut short" : late > 0 ? "Joined " + late + (late == 1 ? " day" : " days") + " late" : "Joined on time");
        e.setJoinedOn(joinedOn);
        if (early) {
            e.setOldToDate(oldTo);
            e.setNewToDate(leave.getToDate());
        }
        e.setRemarks(note);
        events.save(e);
        if (early) changed(leave.getUserId(), joinedOn, oldTo);
        notificationService.notifyUser(leave.getUserId(), "Joining confirmed",
                describe(leave) + " · joined on " + joinedOn.format(NOTE_DAY) + " · confirmed by " + by.display(),
                "/leave/" + leave.getId());
        return null;
    }

    // ------------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public List<LeaveApplication> mine(Long userId) {
        return repository.findTop100ByUserIdOrderByFromDateDescIdDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<LeaveApplication> pending() {
        return repository.findByStatusOrderByCreatedAtAsc(Status.PENDING);
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return repository.countByStatus(Status.PENDING);
    }

    /** Approved leave covering the date. */
    @Transactional(readOnly = true)
    public List<LeaveApplication> onLeave(LocalDate date) {
        return repository.findByStatusAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByFromDateAsc(Status.APPROVED, date, date);
    }

    @Transactional(readOnly = true)
    public List<LeaveApplication> records(Status status) {
        return status == null ? repository.findTop300ByOrderByFromDateDescIdDesc()
                : repository.findTop300ByStatusOrderByFromDateDescIdDesc(status);
    }

    @Transactional(readOnly = true)
    public LeaveApplication find(Long id) {
        return id == null ? null : repository.findById(id).orElse(null);
    }

    /** An application's history (audit trail), oldest first. */
    @Transactional(readOnly = true)
    public List<LeaveEvent> history(Long leaveId) {
        return events.findByLeaveIdOrderByCreatedAtAscIdAsc(leaveId);
    }

    /** Extension / cancellation requests waiting for a decision, oldest first. */
    @Transactional(readOnly = true)
    public List<LeaveEvent> pendingRequests() {
        return events.findByStateOrderByCreatedAtAscIdAsc(State.PENDING);
    }

    @Transactional(readOnly = true)
    public long pendingRequestCount() {
        return events.countByState(State.PENDING);
    }

    /** The open request on a leave, or null. */
    @Transactional(readOnly = true)
    public LeaveEvent openRequest(Long leaveId) {
        return events.findByLeaveIdAndState(leaveId, State.PENDING).stream().findFirst().orElse(null);
    }

    /** Approved, not joined, due back today (last day yesterday). */
    @Transactional(readOnly = true)
    public List<LeaveApplication> dueToday() {
        return repository.findByStatusAndReturnTrackedTrueAndJoinedOnIsNullAndToDateOrderByIdAsc(Status.APPROVED, LocalDate.now().minusDays(1));
    }

    /** Approved, not joined, due back before today: the longest overdue first. */
    @Transactional(readOnly = true)
    public List<LeaveApplication> overdue() {
        return repository.findByStatusAndReturnTrackedTrueAndJoinedOnIsNullAndToDateLessThanOrderByToDateAscIdAsc(Status.APPROVED, LocalDate.now().minusDays(1));
    }

    /** Approved leave starting in the next days (tomorrow .. today + days). */
    @Transactional(readOnly = true)
    public List<LeaveApplication> upcoming(int days) {
        LocalDate today = LocalDate.now();
        return repository.findByStatusAndFromDateBetweenOrderByFromDateAscIdAsc(Status.APPROVED, today.plusDays(1), today.plusDays(days));
    }

    @Transactional(readOnly = true)
    public long upcomingCount(int days) {
        LocalDate today = LocalDate.now();
        return repository.countByStatusAndFromDateBetween(Status.APPROVED, today.plusDays(1), today.plusDays(days));
    }

    /** The latest joining confirmations. */
    @Transactional(readOnly = true)
    public List<LeaveEvent> joinings() {
        return events.findTop100ByKindOrderByCreatedAtDescIdDesc(Kind.JOINING);
    }

    // ------------------------------------------------------------------ helpers

    private String decidable(LeaveApplication leave, Actor approver) {
        if (leave == null) return "Leave application not found.";
        if (leave.getStatus() != Status.PENDING) {
            return "This application is already " + leave.getStatus().name().toLowerCase(Locale.ROOT) + ".";
        }
        if (leave.getUserId().equals(approver.userId())) return "You cannot decide your own leave.";
        return null;
    }

    /** Why the member cannot make a request on the leave now, or null. */
    private String requestable(LeaveApplication leave, Actor member) {
        if (leave == null) return "Leave application not found.";
        if (!leave.getUserId().equals(member.userId())) return "You can only make requests on your own leave.";
        if (leave.getStatus() != Status.APPROVED) return "Requests can only be made on an approved leave.";
        if (leave.isJoined()) return "You have already joined from this leave.";
        if (!events.findByLeaveIdAndState(leave.getId(), State.PENDING).isEmpty()) {
            return "This leave already has a request waiting for a decision.";
        }
        return null;
    }

    /** Why the leave cannot be extended to the new last day, or null. */
    private String extensionProblem(LeaveApplication leave, LocalDate newTo) {
        if (newTo == null || !newTo.isAfter(leave.getToDate())) {
            return "The new return date must be after the present return date (" + leave.getExpectedReturn().format(NOTE_DAY) + ").";
        }
        long total = newTo.toEpochDay() - leave.getFromDate().toEpochDay() + 1;
        if (total > MAX_DAYS) return "With the extension the leave would be " + total + " days; one leave can be at most " + MAX_DAYS + " days.";
        LocalDate extraFrom = leave.getToDate().plusDays(1);
        boolean clash = repository.findByUserIdAndStatusInAndFromDateLessThanEqualAndToDateGreaterThanEqual(leave.getUserId(), OPEN, newTo, extraFrom)
                .stream().anyMatch(o -> !o.getId().equals(leave.getId()));
        if (clash) return "There is another pending or approved leave on some of the extra days.";
        return balance.check(leave.getUserId(), leave.getLeaveType(), extraFrom, newTo, null);
    }

    private void decide(LeaveApplication leave, Status status, Actor approver, String remarks) {
        leave.setStatus(status);
        leave.setDecidedBy(approver.userId());
        String rank = approver.rank();
        leave.setDecidedByName(rank == null || rank.isBlank() ? approver.name() : rank + " " + approver.name());
        leave.setDecidedAt(LocalDateTime.now());
        leave.setRemarks(remarks);
        repository.save(leave);
    }

    private LeaveEvent event(LeaveApplication leave, Kind kind, Actor by, String reason) {
        LeaveEvent e = new LeaveEvent();
        e.setLeaveId(leave.getId());
        e.setUserId(leave.getUserId());
        e.setKind(kind);
        e.setState(State.DONE);
        e.setReason(clip(reason, 500));
        e.setById(by.userId());
        e.setByName(by.display());
        e.setCreatedAt(LocalDateTime.now());
        return e;
    }

    private void log(LeaveApplication leave, Kind kind, Actor by, String note) {
        events.save(event(leave, kind, by, note));
    }

    /** Tells Duty Allotment / Parade State (after commit) that the member's days away changed. */
    private void changed(Long userId, LocalDate from, LocalDate to) {
        publisher.publishEvent(new LeaveChange(userId, from, to));
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? null : t;
    }

    private static String clip(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
