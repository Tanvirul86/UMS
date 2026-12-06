package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.LeaveApplication;
import ums.model.LeaveApplication.Status;
import ums.model.LeaveApplication.Type;
import ums.repo.LeaveApplicationRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * Leave applications: a member applies, an approver (Access: leave EDIT) approves or rejects, and the member can
 * cancel while it is still pending. Permission checks stay in LeaveController.
 */
@Service
public class LeaveService {

    /** Longest single application, in days. */
    public static final int MAX_DAYS = 120;

    private static final EnumSet<Status> OPEN = EnumSet.of(Status.PENDING, Status.APPROVED);

    @Autowired
    private LeaveApplicationRepository repository;
    @Autowired
    private NotificationService notificationService;

    private static final java.time.format.DateTimeFormatter NOTE_DAY =
            java.time.format.DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    /** "P/Lve 10 Dec-12 Dec (3 days)" for notifications. */
    private static String describe(LeaveApplication l) {
        return l.getLeaveType().getLabel() + " " + l.getFromDate().format(NOTE_DAY) + "-" + l.getToDate().format(NOTE_DAY)
                + " (" + l.getDays() + (l.getDays() == 1 ? " day)" : " days)");
    }

    /** The applicant / approver: user id, name, rank and army / BA no. */
    public record Actor(Long userId, String name, String rank, String number) { }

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
        leave.setCreatedAt(LocalDateTime.now());
        repository.save(leave);
        notificationService.notifyApprovers("leave", actor.userId(), "New leave application",
                leave.getDisplayName() + " · " + describe(leave) + " · " + why, "/leave?tab=pending");
        return null;
    }

    @Transactional
    public String approve(Long id, Actor approver) {
        LeaveApplication leave = repository.findById(id).orElse(null);
        String problem = decidable(leave, approver);
        if (problem != null) return problem;
        decide(leave, Status.APPROVED, approver, null);
        notificationService.notifyUser(leave.getUserId(), "Leave approved",
                describe(leave) + " · approved by " + leave.getDecidedByName(), "/leave?tab=mine");
        return null;
    }

    @Transactional
    public String reject(Long id, Actor approver, String remarks) {
        LeaveApplication leave = repository.findById(id).orElse(null);
        String problem = decidable(leave, approver);
        if (problem != null) return problem;
        String note = clean(remarks);
        if (note != null && note.length() > 500) note = note.substring(0, 500);
        decide(leave, Status.REJECTED, approver, note);
        notificationService.notifyUser(leave.getUserId(), "Leave rejected",
                describe(leave) + " · rejected by " + leave.getDecidedByName() + (note == null ? "" : " · " + note), "/leave?tab=mine");
        return null;
    }

    /** The member withdraws their own application while it is still pending. */
    @Transactional
    public String cancel(Long id, Long userId) {
        LeaveApplication leave = repository.findById(id).orElse(null);
        if (leave == null) return "Leave application not found.";
        if (!leave.getUserId().equals(userId)) return "You can only cancel your own application.";
        if (leave.getStatus() != Status.PENDING) return "Only a pending application can be cancelled.";
        leave.setStatus(Status.CANCELLED);
        leave.setDecidedAt(LocalDateTime.now());
        repository.save(leave);
        return null;
    }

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

    private String decidable(LeaveApplication leave, Actor approver) {
        if (leave == null) return "Leave application not found.";
        if (leave.getStatus() != Status.PENDING) {
            return "This application is already " + leave.getStatus().name().toLowerCase(Locale.ROOT) + ".";
        }
        if (leave.getUserId().equals(approver.userId())) return "You cannot decide your own leave.";
        return null;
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

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? null : t;
    }
}
