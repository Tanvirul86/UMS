package ums.module.complaint;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.master.Rank;
import ums.master.RankRepository;
import ums.module.complaint.Complaint.Kind;
import ums.module.complaint.Complaint.Status;
import ums.module.task.UnitTask.Category;
import ums.module.task.UnitTaskService;
import ums.notification.NotificationService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Complain / Advice: JCOs and soldiers write anonymously; Admin and officers read and reply; only SUPERADMIN sees who
 * wrote it. The writer's identity never leaves this class except in rows built for SUPERADMIN (Row.author).
 */
@Service
public class ComplaintService {

    public static final int MAX_SUBJECT = 150;
    public static final int MAX_MESSAGE = 2000;
    public static final int MAX_RESPONSE = 1000;

    @Autowired
    private ComplaintRepository repository;
    @Autowired
    private AuthUserRepository users;
    @Autowired
    private RankRepository ranks;
    @Autowired
    private UnitTaskService unitTaskService;
    @Autowired
    private NotificationService notificationService;

    /** What a page may show. author: "Rank Name (army no)" for SUPERADMIN, otherwise always null. */
    public record Row(Long id, Kind kind, String subject, String message, LocalDateTime createdAt, Status status,
                      String response, String respondedBy, LocalDateTime respondedAt, String author) { }

    /** What the signed-in user may do here. */
    public record Rights(Long userId, boolean canWrite, boolean canRead, boolean canSeeAuthor) { }

    @Transactional(readOnly = true)
    public Rights rights() {
        AuthUser u = currentUser();
        if (u == null) return new Rights(null, false, false, false);
        boolean superAdmin = hasRole(u, "SUPERADMIN");
        boolean reader = superAdmin || unitTaskService.isOfficerLevel(u);
        Category c = u.getRankId() == null ? Category.OTHER : UnitTaskService.category(ranks.findById(u.getRankId()).orElse(null));
        boolean writer = c == Category.JCO || c == Category.OR;
        return new Rights(u.getId(), writer, reader, superAdmin);
    }

    @Transactional
    public String submit(Kind kind, String subject, String message) {
        Rights me = rights();
        if (!me.canWrite()) return "Only JCOs and soldiers can send a complain or advice here.";
        String s = clean(subject), m = message == null ? null : message.trim();
        if (kind == null || m == null || m.isEmpty()) return "Choose Complain or Advice and write the details.";
        if (s != null && s.length() > MAX_SUBJECT) return "The subject can be at most " + MAX_SUBJECT + " characters.";
        if (m.length() > MAX_MESSAGE) return "The details can be at most " + MAX_MESSAGE + " characters.";
        Complaint c = new Complaint();
        c.setKind(kind);
        c.setSubject(s);
        c.setMessage(m);
        c.setUserId(me.userId());
        c.setCreatedAt(LocalDateTime.now());
        c.setStatus(Status.NEW);
        repository.save(c);
        // tell the readers, without any name
        notificationService.notifyUsers(readerIds(me.userId()), "New " + kind.getLabel().toLowerCase(Locale.ROOT) + " (anonymous)",
                title(c), "/complaint?tab=all");
        return null;
    }

    /** Sets the status and the reply (Admin / officers). Returns an error or null. */
    @Transactional
    public String respond(Long id, Status status, String response) {
        Rights me = rights();
        if (!me.canRead()) return "Only Admin and officers can reply.";
        Complaint c = repository.findById(id).orElse(null);
        if (c == null) return "Not found.";
        if (status == null) return "Choose a status.";
        String r = response == null ? null : response.trim();
        if (r != null && r.length() > MAX_RESPONSE) return "The reply can be at most " + MAX_RESPONSE + " characters.";
        c.setStatus(status);
        boolean replyChanged = !java.util.Objects.equals(emptyToNull(r), c.getResponse());
        if (replyChanged) {
            c.setResponse(emptyToNull(r));
            c.setRespondedBy(c.getResponse() == null ? null : currentName());
            c.setRespondedAt(c.getResponse() == null ? null : LocalDateTime.now());
        }
        repository.save(c);
        if (replyChanged && c.getResponse() != null) {
            notificationService.notifyUser(c.getUserId(), "Reply to your " + c.getKind().getLabel().toLowerCase(Locale.ROOT),
                    title(c) + " · " + c.getResponse(), "/complaint?tab=mine");
        }
        return null;
    }

    /** The signed-in member's own submissions (without author). */
    @Transactional(readOnly = true)
    public List<Row> mine() {
        Rights me = rights();
        if (me.userId() == null) return List.of();
        return repository.findTop100ByUserIdOrderByCreatedAtDescIdDesc(me.userId()).stream().map(c -> row(c, null)).toList();
    }

    /** Every submission for Admin / officers; the author only for SUPERADMIN. */
    @Transactional(readOnly = true)
    public List<Row> all(Status status) {
        Rights me = rights();
        if (!me.canRead()) return List.of();
        List<Complaint> list = status == null ? repository.findTop300ByOrderByCreatedAtDescIdDesc()
                : repository.findTop300ByStatusOrderByCreatedAtDescIdDesc(status);
        if (!me.canSeeAuthor()) return list.stream().map(c -> row(c, null)).toList();
        Map<Long, String> names = new HashMap<>();
        Map<Long, String> rankNames = new HashMap<>();
        List<Row> out = new ArrayList<>();
        for (Complaint c : list) {
            String author = names.computeIfAbsent(c.getUserId(), id -> users.findById(id).map(u -> {
                String rank = u.getRankId() == null ? "" : rankNames.computeIfAbsent(u.getRankId(),
                        r -> ranks.findById(r).map(ComplaintService::rankShort).orElse(""));
                return (rank.isEmpty() ? "" : rank + " ") + u.getFullName() + " (" + u.getUsername() + ")";
            }).orElse("Unknown user #" + id));
            out.add(row(c, author));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public long newCount() {
        return repository.countByStatus(Status.NEW);
    }

    // ------------------------------------------------------------------ helpers

    private static Row row(Complaint c, String author) {
        return new Row(c.getId(), c.getKind(), c.getSubject(), c.getMessage(), c.getCreatedAt(), c.getStatus(),
                c.getResponse(), c.getRespondedBy(), c.getRespondedAt(), author);
    }

    /** Admin, SUPERADMIN and officer-level users who are enabled, except the writer. */
    private List<Long> readerIds(Long except) {
        List<Long> ids = new ArrayList<>();
        for (AuthUser u : users.findAll()) {
            if (u.getId().equals(except) || !Boolean.TRUE.equals(u.getEnabled())) continue;
            if (hasRole(u, "SUPERADMIN") || unitTaskService.isOfficerLevel(u)) ids.add(u.getId());
        }
        return ids;
    }

    private AuthUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? null : users.findByUsername(auth.getName());
    }

    private String currentName() {
        AuthUser u = currentUser();
        if (u == null) return null;
        String rank = u.getRankId() == null ? "" : ranks.findById(u.getRankId()).map(ComplaintService::rankShort).orElse("");
        return (rank.isEmpty() ? "" : rank + " ") + u.getFullName();
    }

    private static String rankShort(Rank r) {
        return r.getShortName() != null && !r.getShortName().isBlank() ? r.getShortName().trim() : r.getEnName();
    }

    private static boolean hasRole(AuthUser u, String role) {
        return u.getAuthRoles() != null && u.getAuthRoles().stream()
                .anyMatch(r -> r.getAuthority() != null && r.getAuthority().equalsIgnoreCase(role));
    }

    /** The subject, or the start of the details when there is none (for notifications). */
    private static String title(Complaint c) {
        if (c.getSubject() != null) return c.getSubject();
        String m = c.getMessage().replaceAll("\\s+", " ").trim();
        return m.length() > 60 ? m.substring(0, 60) + "…" : m;
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? null : t;
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
