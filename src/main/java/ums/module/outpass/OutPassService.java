package ums.module.outpass;

import ums.notification.NotificationService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.outpass.OutPass.Priority;
import ums.module.outpass.OutPass.Status;
import ums.module.outpass.OutPass.Type;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Out-pass rules: validation, priority from the reason, time extensions, approve / reject, arrival, timeout and
 * overdue. Permission checks stay in OutPassController (Access table, url "outpass").
 */
@Service
public class OutPassService {

    /** Reasons offered on the form; "Other" lets the member type one. */
    public static final List<String> REASONS = List.of(
            "Medical Emergency", "Blood Donation", "Family Meeting", "Attending Wedding", "Shopping",
            "Visiting Restaurant", "Other");

    private static final Set<String> HIGH_CAUSES = Set.of("medical emergency", "blood donation");
    private static final Set<String> MEDIUM_CAUSES = Set.of("family meeting");
    /** A typed reason can flag urgency with one of these words. */
    private static final Pattern HIGH_WORDS = Pattern.compile("\\b(emg|emergency)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MEDIUM_WORDS = Pattern.compile("\\b(mdm|medium)\\b", Pattern.CASE_INSENSITIVE);

    private static final Set<Status> OPEN = EnumSet.of(Status.PENDING, Status.APPROVED);

    @Autowired
    private OutPassRepository repository;
    @Autowired
    private NotificationService notificationService;

    private static final java.time.format.DateTimeFormatter NOTE_DAY =
            java.time.format.DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    /** "06 Dec, 10:30-14:00" for notifications. */
    private static String describe(OutPass p) {
        return p.getOutDate().format(NOTE_DAY) + ", " + p.getOutTime() + "-" + p.getExpectedReturn();
    }

    /** What a submit led to: an error to show, an extension the member must confirm, or the saved request. */
    public record SubmitResult(String error, OutPass extensionOf, LocalTime mergedOut, LocalTime mergedReturn, OutPass saved) {
        static SubmitResult error(String message) { return new SubmitResult(message, null, null, null, null); }
    }

    /** The person acting: user id, name, rank and BA no from the session. */
    public record Actor(Long userId, String name, String rank, String baNo) { }

    // ------------------------------------------------------------------ rules

    public static Priority priority(String cause) {
        String c = cause == null ? "" : cause.trim();
        String lower = c.toLowerCase(Locale.ROOT);
        if (HIGH_CAUSES.contains(lower) || HIGH_WORDS.matcher(c).find()) return Priority.HIGH;
        if (MEDIUM_CAUSES.contains(lower) || MEDIUM_WORDS.matcher(c).find()) return Priority.MEDIUM;
        return Priority.LOW;
    }

    /** Overlapping or touching ranges (10:00-11:00 and 11:00-12:00 touch). */
    static boolean overlapsOrTouches(LocalTime aStart, LocalTime aEnd, LocalTime bStart, LocalTime bEnd) {
        return !(bEnd.isBefore(aStart) || bStart.isAfter(aEnd));
    }

    // ------------------------------------------------------------------ submit

    /**
     * Validates and saves a request. When it overlaps one the member already has that day, nothing is saved until
     * the member confirms (confirmExtension = true); it is then saved as an EXTENSION of that request.
     */
    @Transactional
    public SubmitResult submit(Actor actor, LocalDate date, LocalTime out, LocalTime ret, String cause, boolean confirmExtension) {
        expireTimeouts();
        String reason = cause == null ? "" : cause.trim();
        if (date == null || out == null || ret == null || reason.isEmpty()) {
            return SubmitResult.error("All fields are required.");
        }
        if (reason.length() > 500) {
            return SubmitResult.error("The reason can be at most 500 characters.");
        }
        LocalDateTime now = LocalDateTime.now();
        if (date.isBefore(now.toLocalDate())) {
            return SubmitResult.error("The date cannot be in the past.");
        }
        LocalTime nowTime = now.toLocalTime().truncatedTo(ChronoUnit.MINUTES);
        if (date.equals(now.toLocalDate()) && out.isBefore(nowTime)) {
            return SubmitResult.error("Departure time cannot be before the current time (" + nowTime + " hrs).");
        }
        if (!ret.isAfter(out)) {
            return SubmitResult.error("Return time must be after departure time.");
        }

        OutPass existing = repository.findByUserIdAndOutDateAndTypeAndStatusIn(actor.userId(), date, Type.NEW, OPEN).stream()
                .filter(p -> overlapsOrTouches(p.getOutTime(), p.getExpectedReturn(), out, ret))
                .findFirst().orElse(null);
        LocalTime mergedOut = existing == null ? null : min(existing.getOutTime(), out);
        LocalTime mergedReturn = existing == null ? null : max(existing.getExpectedReturn(), ret);
        if (existing != null && !confirmExtension) {
            return new SubmitResult(null, existing, mergedOut, mergedReturn, null);
        }

        OutPass pass = new OutPass();
        pass.setUserId(actor.userId());
        pass.setRequesterName(actor.name());
        pass.setRequesterRank(actor.rank());
        pass.setRequesterBaNo(actor.baNo());
        pass.setOutDate(date);
        pass.setOutTime(out);
        pass.setExpectedReturn(ret);
        pass.setCause(reason);
        pass.setPriority(priority(reason));
        pass.setStatus(Status.PENDING);
        pass.setCreatedAt(now);
        if (existing != null) {
            pass.setType(Type.EXTENSION);
            pass.setOriginalId(existing.getId());
        }
        OutPass saved = repository.save(pass);
        notificationService.notifyApprovers("outpass", actor.userId(),
                saved.isExtension() ? "Out-pass time extension request" : "New out-pass request",
                saved.getDisplayName() + " · " + describe(saved) + " · " + saved.getCause(), "/outpass?tab=pending");
        return new SubmitResult(null, null, null, null, saved);
    }

    // ------------------------------------------------------------------ decisions

    /** Approves a pending request. An extension widens its original to cover both ranges and approves it. */
    @Transactional
    public String approve(Long id, Actor approver) {
        expireTimeouts();
        OutPass pass = repository.findById(id).orElse(null);
        String problem = decidable(pass, approver);
        if (problem != null) return problem;

        if (pass.isExtension()) {
            OutPass original = pass.getOriginalId() == null ? null : repository.findById(pass.getOriginalId()).orElse(null);
            if (original == null || !OPEN.contains(original.getStatus())) {
                return "The request this extends is no longer pending or approved; reject this extension instead.";
            }
            original.setOutTime(min(original.getOutTime(), pass.getOutTime()));
            original.setExpectedReturn(max(original.getExpectedReturn(), pass.getExpectedReturn()));
            if (original.getStatus() == Status.PENDING) {
                decide(original, Status.APPROVED, approver, null);
            }
            repository.save(original);
        }
        decide(pass, Status.APPROVED, approver, null);
        repository.save(pass);
        notificationService.notifyUser(pass.getUserId(),
                pass.isExtension() ? "Out-pass extension approved" : "Out-pass approved",
                describe(pass) + " · approved by " + pass.getDecidedByName(), "/outpass?tab=mine");
        return null;
    }

    @Transactional
    public String reject(Long id, Actor approver, String remarks) {
        expireTimeouts();
        OutPass pass = repository.findById(id).orElse(null);
        String problem = decidable(pass, approver);
        if (problem != null) return problem;
        String note = remarks == null ? null : remarks.trim();
        if (note != null && note.length() > 500) note = note.substring(0, 500);
        decide(pass, Status.REJECTED, approver, note == null || note.isEmpty() ? null : note);
        repository.save(pass);
        notificationService.notifyUser(pass.getUserId(), "Out-pass rejected",
                describe(pass) + " · rejected by " + pass.getDecidedByName()
                        + (pass.getRemarks() == null ? "" : " · " + pass.getRemarks()), "/outpass?tab=mine");
        return null;
    }

    /** "I have returned": only the member's own approved request, once. */
    @Transactional
    public String arrival(Long id, Long userId) {
        OutPass pass = repository.findById(id).orElse(null);
        if (pass == null) return "Out-pass not found.";
        if (!pass.getUserId().equals(userId)) return "You can only record the return for your own out-pass.";
        if (pass.isExtension() || pass.getStatus() != Status.APPROVED) return "Only an approved out-pass can be marked as returned.";
        if (pass.getArrivalAt() != null) return "Return already recorded.";
        pass.setArrivalAt(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES));
        repository.save(pass);
        return null;
    }

    private String decidable(OutPass pass, Actor approver) {
        if (pass == null) return "Out-pass not found.";
        if (pass.getStatus() != Status.PENDING) {
            return "This request is already " + pass.getStatus().name().toLowerCase(Locale.ROOT) + ".";
        }
        if (pass.getUserId().equals(approver.userId())) return "You cannot decide your own out-pass.";
        return null;
    }

    private static void decide(OutPass pass, Status status, Actor approver, String remarks) {
        pass.setStatus(status);
        pass.setDecidedBy(approver.userId());
        String rank = approver.rank();
        pass.setDecidedByName(rank == null || rank.isBlank() ? approver.name() : rank + " " + approver.name());
        pass.setDecidedAt(LocalDateTime.now());
        pass.setRemarks(remarks);
    }

    // ------------------------------------------------------------------ lists

    /** Pending requests whose return time has passed become TIMEOUT (run before every list or decision). */
    @Transactional
    public int expireTimeouts() {
        LocalDateTime now = LocalDateTime.now();
        return repository.expirePending(now.toLocalDate(), now.toLocalTime());
    }

    @Transactional
    public List<OutPass> mine(Long userId) {
        expireTimeouts();
        return withOriginals(repository.findTop100ByUserIdOrderByOutDateDescOutTimeDescIdDesc(userId));
    }

    /** Pending, most urgent first, then oldest first. */
    @Transactional
    public List<OutPass> pending() {
        expireTimeouts();
        List<OutPass> list = new ArrayList<>(repository.findByStatusOrderByCreatedAtAsc(Status.PENDING));
        list.sort(Comparator.comparing(OutPass::getPriority)); // stable: keeps oldest first within a priority
        return withOriginals(list);
    }

    /** Approved, not back, return time passed; longest overdue first. */
    @Transactional(readOnly = true)
    public List<OutPass> overdue() {
        LocalDateTime now = LocalDateTime.now();
        List<OutPass> list = new ArrayList<>();
        for (OutPass p : repository.findByStatusAndTypeAndArrivalAtIsNullAndOutDateLessThanEqual(Status.APPROVED, Type.NEW, now.toLocalDate())) {
            if (p.isOverdue(now)) list.add(p);
        }
        list.sort(Comparator.comparing((OutPass p) -> p.minutesOverdue(now)).reversed());
        return list;
    }

    /** Latest 300 requests, optionally only one date and/or status. */
    @Transactional
    public List<OutPass> records(LocalDate date, Status status) {
        expireTimeouts();
        List<OutPass> list;
        if (date != null && status != null) list = repository.findTop300ByOutDateAndStatusOrderByOutTimeDescIdDesc(date, status);
        else if (date != null) list = repository.findTop300ByOutDateOrderByOutTimeDescIdDesc(date);
        else if (status != null) list = repository.findTop300ByStatusOrderByOutDateDescOutTimeDescIdDesc(status);
        else list = repository.findTop300ByOrderByOutDateDescOutTimeDescIdDesc();
        return withOriginals(list);
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return repository.countByStatus(Status.PENDING);
    }

    /** Fills OutPass.original on extensions so the page can show the range before the merge. */
    private List<OutPass> withOriginals(List<OutPass> list) {
        Set<Long> ids = new HashSet<>();
        for (OutPass p : list) if (p.isExtension() && p.getOriginalId() != null) ids.add(p.getOriginalId());
        if (!ids.isEmpty()) {
            Map<Long, OutPass> byId = new HashMap<>();
            repository.findAllById(ids).forEach(o -> byId.put(o.getId(), o));
            for (OutPass p : list) if (p.isExtension()) p.setOriginal(byId.get(p.getOriginalId()));
        }
        return list;
    }

    private static LocalTime min(LocalTime a, LocalTime b) { return a.isBefore(b) ? a : b; }
    private static LocalTime max(LocalTime a, LocalTime b) { return a.isAfter(b) ? a : b; }
}
