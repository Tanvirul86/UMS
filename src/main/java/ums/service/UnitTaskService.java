package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.Rank;
import ums.model.UnitTask;
import ums.model.UnitTask.Category;
import ums.model.UnitTask.Priority;
import ums.model.UnitTask.Status;
import ums.model.UnitTaskPhoto;
import ums.model.UnitTaskUpdate;
import ums.model.UnitTaskUpdate.Kind;
import ums.model.auth.AuthUser;
import ums.repo.RankRepository;
import ums.repo.UnitTaskPhotoRepository;
import ums.repo.UnitTaskRepository;
import ums.repo.UnitTaskUpdateRepository;
import ums.repo.auth.AuthUserRepository;

import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Tasks given by officers to JCOs, NCOs and ORs: an officer (see isOfficerLevel) assigns a task to one or more members;
 * each assignee starts it, posts progress updates (percent and note) and finishes it; the giver can edit or cancel it,
 * and rates it (1-5) once it is done. Every step except the rating is kept as a UnitTaskUpdate, and the other side is
 * told under the bell. The rating is never shown or sent to the assignee.
 */
@Service
public class UnitTaskService {

    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
    public static final int MAX_ASSIGNEES = 300;  // "Add all shown" can pick a whole group (about 170 NCOs)
    /** Completion photos per task. */
    public static final int MAX_PHOTOS = 5;

    @Autowired
    private UnitTaskRepository repository;
    @Autowired
    private UnitTaskUpdateRepository updates;
    @Autowired
    private AuthUserRepository users;
    @Autowired
    private RankRepository ranks;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private DashboardService dashboardService;
    @Autowired
    private UnitTaskPhotoRepository photos;
    @Autowired
    private TaskPerformanceService performance;

    /** The person acting: user id and "rank name". */
    public record Actor(Long userId, String name) { }

    /**
     * A member that a task can be given to (assignee picker); group is the report group label (JCO / NCO / Snk / NC),
     * active = ongoing tasks, rating = overall rating (null when not assessed yet), assessed = rated tasks and courses.
     */
    public record Member(String username, String label, Category category, String group, int active, Double rating, int assessed) { }

    /** Active first, then by priority (high first) and due date. */
    private static final Comparator<UnitTask> ORDER = Comparator
            .comparing((UnitTask t) -> !t.isActive())
            .thenComparing(UnitTask::getPriority)
            .thenComparing(t -> t.getDueDate() == null ? LocalDate.MAX : t.getDueDate());

    @Transactional(readOnly = true)
    public List<UnitTask> assignedTo(Long userId) {
        return sorted(repository.findTop200ByAssignedToOrderByCreatedAtDesc(userId));
    }

    @Transactional(readOnly = true)
    public List<UnitTask> givenBy(Long userId) {
        return sorted(repository.findTop200ByCreatedByOrderByCreatedAtDesc(userId));
    }

    @Transactional(readOnly = true)
    public List<UnitTask> all() {
        return sorted(repository.findTop300ByOrderByCreatedAtDesc());
    }

    @Transactional(readOnly = true)
    public Optional<UnitTask> find(Long id) {
        return repository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<UnitTaskUpdate> history(Long taskId) {
        return updates.findByTaskIdOrderByCreatedAtAscIdAsc(taskId);
    }

    @Transactional(readOnly = true)
    public long activeCount(Long userId) {
        return repository.countByAssignedToAndStatusIn(userId, List.of(Status.OPEN, Status.IN_PROGRESS));
    }

    /** Only these tasks of a list (null = all categories). */
    public static List<UnitTask> ofCategory(List<UnitTask> tasks, Category category) {
        if (category == null) return tasks;
        return tasks.stream().filter(t -> t.getAssignedCategory() == category).toList();
    }

    /** Roles that act as officers here whatever their rank (role accounts have no rank). */
    private static final Set<String> OFFICER_ROLES = Set.of("SUPERADMIN", "ADMIN", "ADJT", "COY_COMD");

    /**
     * Officer level: an officer by rank, or an officer's role account (SuperAdmin, Admin, Adjt, Coy Comd). Only they
     * give and rate tasks and see the performance report; JCOs (also BSM / CSM accounts) do not.
     */
    @Transactional(readOnly = true)
    public boolean isOfficerLevel(AuthUser user) {
        if (user == null) return false;
        if (user.getAuthRoles() != null && user.getAuthRoles().stream().anyMatch(r -> r.getAuthority() != null
                && OFFICER_ROLES.contains(r.getAuthority().toUpperCase(Locale.ROOT)))) {
            return true;
        }
        return user.getRankId() != null && category(ranks.findById(user.getRankId()).orElse(null)) == Category.OFFICER;
    }

    /** isOfficerLevel for the signed-in user (also used by the dashboard template, @unitTaskService). */
    @Transactional(readOnly = true)
    public boolean isCurrentUserOfficerLevel() {
        org.springframework.security.core.Authentication auth =
                org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        return auth != null && isOfficerLevel(users.findByUsername(auth.getName()));
    }

    /** Tasks go to JCOs, ORs (NCOs and Snks) and NCs only: not to officers or to accounts without a rank. */
    public static boolean canBeAssigned(Category category) {
        return category == Category.JCO || category == Category.OR || category == Category.NC;
    }

    /** Active members for the assignee picker: JCOs, then ORs and NCs, each by rank and name. Officers are left out. */
    @Transactional(readOnly = true)
    public List<Member> members() {
        Map<Long, Rank> rankById = new HashMap<>();
        ranks.findAll().forEach(r -> rankById.put(r.getId(), r));
        List<AuthUser> list = new ArrayList<>(users.findByEnabledTrue());
        list.removeIf(u -> !canBeAssigned(category(rankById.get(u.getRankId()))));
        list.sort(Comparator.comparing((AuthUser u) -> category(rankById.get(u.getRankId())))
                .thenComparing(u -> rankOrder(rankById.get(u.getRankId())))
                .thenComparing(u -> u.getFullName() == null ? u.getUsername() : u.getFullName(), String.CASE_INSENSITIVE_ORDER));
        Map<Long, TaskPerformanceService.Row> perf = performance.overallByUser();
        List<Member> out = new ArrayList<>();
        for (AuthUser u : list) {
            Rank rank = rankById.get(u.getRankId());
            TaskPerformanceService.Group g = TaskPerformanceService.group(rank);
            TaskPerformanceService.Row r = perf.get(u.getId());
            out.add(new Member(u.getUsername(), displayName(u), category(rank), g == null ? "Other" : g.getLabel(),
                    r == null ? 0 : r.active(), r == null ? null : r.avgRating(), r == null ? 0 : r.getAssessed()));
        }
        return out;
    }

    /**
     * Gives the task to each member listed (usernames: army / BA no; separated by commas, spaces or new lines).
     * One task per member, so each one updates and finishes their own. Returns an error or null.
     */
    @Transactional
    public String create(Actor giver, String title, String details, Collection<String> assigneeUsernames, LocalDate due, Priority priority) {
        String t = clean(title), d = clean(details);
        Set<String> names = new LinkedHashSet<>();
        if (assigneeUsernames != null) {
            for (String raw : assigneeUsernames) {
                if (raw == null) continue;
                for (String part : raw.split("[,;\\s]+")) if (!part.isBlank()) names.add(part.trim());
            }
        }
        if (t == null || names.isEmpty()) return "Task and assignee are required.";
        if (t.length() > 200) return "The task can be at most 200 characters.";
        if (d != null && d.length() > 1000) return "The details can be at most 1000 characters.";
        if (due != null && due.isBefore(LocalDate.now())) return "The due date cannot be in the past.";
        if (names.size() > MAX_ASSIGNEES) return "A task can be given to at most " + MAX_ASSIGNEES + " members at once.";
        List<AuthUser> assignees = new ArrayList<>();
        for (String who : names) {
            AuthUser a = users.findByUsername(who);
            if (a == null) return "No user with username \"" + who + "\".";
            if (!Boolean.TRUE.equals(a.getEnabled())) return a.getUsername() + " is not an active user.";
            Category c = category(a.getRankId() == null ? null : ranks.findById(a.getRankId()).orElse(null));
            if (!canBeAssigned(c)) return displayName(a) + ": tasks can only be given to JCOs, NCOs, ORs and NCs.";
            assignees.add(a);
        }

        for (AuthUser assignee : assignees) {
            UnitTask task = new UnitTask();
            task.setTitle(t);
            task.setDetails(d);
            task.setAssignedTo(assignee.getId());
            task.setAssignedName(displayName(assignee));
            task.setAssignedCategory(category(assignee.getRankId() == null ? null : ranks.findById(assignee.getRankId()).orElse(null)));
            task.setCreatedBy(giver.userId());
            task.setCreatedByName(giver.name());
            task.setDueDate(due);
            task.setPriority(priority == null ? Priority.MEDIUM : priority);
            task.setStatus(Status.OPEN);
            task.setProgress(0);
            task.setCreatedAt(LocalDateTime.now());
            repository.save(task);
            log(task, Kind.GIVEN, null, null, giver);
            if (!assignee.getId().equals(giver.userId())) {
                notificationService.notifyUser(assignee.getId(), "New task",
                        t + " · from " + giver.name() + (due == null ? "" : " · due " + due.format(DUE)), "/task/" + task.getId());
            }
        }
        return null;
    }

    /** The giver (or someone who sees all tasks) changes an active task; the assignee is told. */
    @Transactional
    public String edit(Long id, Actor actor, boolean canManageAll, String title, String details, LocalDate due, Priority priority) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getCreatedBy().equals(actor.userId()) && !canManageAll) return "Only the person who gave the task can edit it.";
        if (!task.isActive()) return "A " + task.getStatus().getLabel().toLowerCase(Locale.ROOT) + " task cannot be edited.";
        String t = clean(title), d = clean(details);
        if (t == null) return "The task is required.";
        if (t.length() > 200) return "The task can be at most 200 characters.";
        if (d != null && d.length() > 1000) return "The details can be at most 1000 characters.";
        if (due != null && due.isBefore(LocalDate.now()) && !due.equals(task.getDueDate())) return "The due date cannot be in the past.";
        task.setTitle(t);
        task.setDetails(d);
        if (due != null && !due.equals(task.getDueDate())) task.setOverdueAlertedOn(null); // alert again for the new date
        task.setDueDate(due);
        task.setPriority(priority == null ? task.getPriority() : priority);
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        log(task, Kind.EDITED, null, null, actor);
        if (!task.getAssignedTo().equals(actor.userId())) {
            notificationService.notifyUser(task.getAssignedTo(), "Task changed", t + " · by " + actor.name(), "/task/" + id);
        }
        return null;
    }

    /** The assignee starts the task. */
    @Transactional
    public String start(Long id, Actor actor) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getAssignedTo().equals(actor.userId())) return "Only the assignee can start this task.";
        if (task.getStatus() != Status.OPEN) return "Only an open task can be started.";
        task.setStatus(Status.IN_PROGRESS);
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        log(task, Kind.STARTED, task.getProgress(), null, actor);
        return null;
    }

    /**
     * The assignee reports progress (a note and / or a step); an open task becomes in progress. The giver is told.
     * A long task (UnitTask.isStepped: due 3 days or more after it was given) moves in steps of 25%, 50%, 75%; a
     * short one takes notes only. 100% is always the completion report (done).
     */
    @Transactional
    public String update(Long id, Actor actor, Integer progress, String note) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getAssignedTo().equals(actor.userId())) return "Only the assignee can update this task.";
        if (!task.isActive()) return "This task is already " + task.getStatus().getLabel().toLowerCase(Locale.ROOT) + ".";
        String n = cut(clean(note), 500);
        if (progress != null && progress.equals(task.getProgressValue())) progress = null;  // no change
        if (progress != null && progress == 100) return "To finish the task, submit the completion report with a photo.";
        if (progress != null) {
            if (!task.isStepped()) return "This task is due within " + UnitTask.STEP_DAYS + " days: post a note, then submit the completion report.";
            if (!UnitTask.STEPS.contains(progress)) return "Report progress in steps: 25%, 50%, 75%. 100% is the completion report.";
            if (progress < task.getProgressValue()) return "Progress cannot go back.";
        }
        if (n == null && progress == null) return "Write what was done, or choose the next step.";
        if (progress != null) task.setProgress(progress);
        if (n != null) task.setLastUpdate(n);
        task.setStatus(Status.IN_PROGRESS);
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        log(task, Kind.UPDATE, task.getProgress(), n, actor);
        if (!task.getCreatedBy().equals(actor.userId())) {
            notificationService.notifyUser(task.getCreatedBy(), progress != null ? "Task " + progress + "% done" : "Task update",
                    task.getTitle() + " · " + task.getProgressValue() + "% · " + task.getAssignedName() + (n == null ? "" : " · " + n), "/task/" + id);
        }
        return null;
    }

    /**
     * The assignee finishes the task with a completion report (required: what was done) and at least one photo; the
     * officer who gave it is told under the bell, with the report, so they can rate it.
     */
    /** Finishing needs the completion report and 1 to MAX_PHOTOS completion photos (JPG / PNG). */
    @Transactional
    public String done(Long id, Actor actor, String note, List<MultipartFile> uploads) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getAssignedTo().equals(actor.userId())) return "Only the assignee can finish this task.";
        if (!task.isActive()) return "This task is already " + task.getStatus().getLabel().toLowerCase(Locale.ROOT) + ".";
        String n = cut(clean(note), 500);
        if (n == null) return "Write the completion report: what was done.";
        // read every photo before anything is saved, so a bad file leaves the task as it was
        List<MultipartFile> files = new ArrayList<>();
        if (uploads != null) for (MultipartFile f : uploads) if (f != null && !f.isEmpty()) files.add(f);
        if (files.isEmpty()) return "Add at least one completion photo.";
        if (files.size() > MAX_PHOTOS) return "At most " + MAX_PHOTOS + " photos.";
        List<BufferedImage> images = new ArrayList<>();
        for (MultipartFile f : files) {
            BufferedImage img;
            try {
                img = ImageIO.read(new ByteArrayInputStream(f.getBytes()));
            } catch (IOException e) {
                img = null;
            }
            if (img == null) return "\"" + f.getOriginalFilename() + "\" is not a JPG or PNG photo.";
            images.add(img);
        }
        for (BufferedImage img : images) {
            UnitTaskPhoto p = new UnitTaskPhoto();
            p.setTaskId(task.getId());
            p.setContentType("image/jpeg");
            p.setData(GalleryService.jpeg(GalleryService.scale(img, GalleryService.MAX_SIDE), 0.85f));
            p.setThumb(GalleryService.jpeg(GalleryService.scale(img, GalleryService.THUMB_SIDE), 0.8f));
            p.setCreatedAt(LocalDateTime.now());
            photos.save(p);
        }
        task.setStatus(Status.DONE);
        task.setProgress(100);
        task.setNote(n);
        task.setCompletedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        log(task, Kind.DONE, 100, n, actor);
        if (!task.getCreatedBy().equals(actor.userId())) {
            notificationService.notifyUser(task.getCreatedBy(), "Task completed · rate it",
                    task.getTitle() + " · by " + task.getAssignedName() + " · " + n
                            + " · " + images.size() + (images.size() == 1 ? " photo" : " photos"), "/task/" + id);
        }
        return null;
    }

    /** The giver (or someone who sees all tasks) cancels a task that is not done; the assignee is told. */
    @Transactional
    public String cancel(Long id, Actor actor, boolean canManageAll, String reason) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getCreatedBy().equals(actor.userId()) && !canManageAll) return "Only the person who gave the task can cancel it.";
        if (!task.isActive()) return "This task is already " + task.getStatus().getLabel().toLowerCase(Locale.ROOT) + ".";
        String n = cut(clean(reason), 500);
        task.setStatus(Status.CANCELLED);
        task.setNote(n);
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        log(task, Kind.CANCELLED, null, n, actor);
        if (!task.getAssignedTo().equals(actor.userId())) {
            notificationService.notifyUser(task.getAssignedTo(), "Task cancelled", task.getTitle(), "/task/" + id);
        }
        return null;
    }

    /**
     * The giver (or someone who sees all tasks) gives the assignee more time: a later due date, from today on, with a
     * reason. The overdue alert can go out again for the new date; the assignee is told.
     */
    @Transactional
    public String extend(Long id, Actor actor, boolean canManageAll, LocalDate newDue, String reason) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getCreatedBy().equals(actor.userId()) && !canManageAll) return "Only the officer who gave the task can extend it.";
        if (!task.isActive()) return "Only an open or in-progress task can be extended.";
        if (newDue == null) return "Choose the new due date.";
        if (newDue.isBefore(LocalDate.now())) return "The new due date cannot be in the past.";
        if (task.getDueDate() != null && !newDue.isAfter(task.getDueDate())) return "The new due date must be after the present one.";
        String why = cut(clean(reason), 400);
        java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
        String change = (task.getDueDate() == null ? "No date" : task.getDueDate().format(f)) + " → " + newDue.format(f);
        task.setDueDate(newDue);
        task.setOverdueAlertedOn(null);
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        String note = why == null ? change : change + ": " + why;
        log(task, Kind.EXTENDED, null, note, actor);
        if (!task.getAssignedTo().equals(actor.userId())) {
            notificationService.notifyUser(task.getAssignedTo(), "Deadline extended", task.getTitle() + " · now due " + newDue.format(f)
                    + (why == null ? "" : " · " + why), "/task/" + id);
        }
        return null;
    }

    /**
     * Overdue alerts: each open or in-progress task past its due date, once per due date, alerts the assignee and the
     * officer who gave it. Runs every hour and when the app starts.
     */
    @Transactional
    @org.springframework.scheduling.annotation.Scheduled(cron = "0 5 * * * *")
    public int alertOverdue() {
        LocalDate today = LocalDate.now();
        int n = 0;
        for (UnitTask t : repository.findByStatusInAndDueDateBeforeAndOverdueAlertedOnIsNull(List.of(Status.OPEN, Status.IN_PROGRESS), today)) {
            String due = t.getDueDate().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH));
            notificationService.notifyUser(t.getAssignedTo(), "Task overdue", t.getTitle() + " · was due " + due + ". Finish it or ask for more time.", "/task/" + t.getId());
            if (!t.getCreatedBy().equals(t.getAssignedTo())) {
                notificationService.notifyUser(t.getCreatedBy(), "Task overdue · " + t.getAssignedName(), t.getTitle() + " · was due " + due
                        + ". You can extend the deadline.", "/task/" + t.getId());
            }
            t.setOverdueAlertedOn(today);
            repository.save(t);
            log(t, Kind.OVERDUE, t.getProgress(), "Due " + due + ", not done", new Actor(null, "System"));
            n++;
        }
        return n;
    }

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void alertOverdueAtStart() {
        alertOverdue();
    }

    /**
     * The giver rates a done task: 1 (poor) to 5 (excellent), with an optional remark. It can be changed later. Not
     * logged in the history and not notified, because the assignee sees both.
     */
    @Transactional
    public String rate(Long id, Actor actor, Integer stars, String remark) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getCreatedBy().equals(actor.userId())) return "Only the officer who gave the task can rate it.";
        if (task.getStatus() != Status.DONE) return "A task can be rated once it is done.";
        if (stars == null || stars < 1 || stars > 5) return "Choose a rating from 1 to 5.";
        task.setRating(stars);
        task.setRatingRemark(cut(clean(remark), 500));
        task.setRatedAt(LocalDateTime.now());
        repository.save(task);
        return null;
    }

    /** Completion photo ids of a task. */
    @Transactional(readOnly = true)
    public List<Long> photoIds(Long taskId) {
        return photos.findIdsByTaskId(taskId);
    }

    /** One completion photo (with its task id, for the access check). */
    @Transactional(readOnly = true)
    public Optional<UnitTaskPhoto> photo(Long photoId) {
        return photos.findById(photoId).map(p -> {
            p.getData();  // load the lazy columns inside the transaction
            p.getThumb();
            return p;
        });
    }

    /** Officer / JCO / OR / NC from the rank's place in the rank list (priority). */
    public static Category category(Rank rank) {
        if (rank == null) return Category.OTHER;
        String en = rank.getEnName() == null ? "" : rank.getEnName().toLowerCase(Locale.ROOT);
        if (en.contains("non-combatant")) return Category.NC;
        if (en.contains("warrant officer")) return Category.JCO;
        if (en.contains("general") || en.contains("colonel") || en.equals("major") || en.equals("captain") || en.contains("lieutenant")) {
            return Category.OFFICER;
        }
        if (en.contains("sergeant") || en.contains("corporal") || en.contains("sainik") || en.contains("soldier")) return Category.OR;
        return Category.OTHER;
    }

    private static int rankOrder(Rank rank) {
        if (rank == null || rank.getPriority() == null) return 999;
        try {
            return Integer.parseInt(rank.getPriority().trim());
        } catch (NumberFormatException e) {
            return 999;
        }
    }

    private void log(UnitTask task, Kind kind, Integer progress, String note, Actor actor) {
        UnitTaskUpdate u = new UnitTaskUpdate();
        u.setTaskId(task.getId());
        u.setKind(kind);
        u.setProgress(progress);
        u.setNote(note);
        u.setUserId(actor.userId());
        u.setUserName(actor.name());
        u.setCreatedAt(LocalDateTime.now());
        updates.save(u);
    }

    private String displayName(AuthUser user) {
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = user.getFullName() == null ? user.getUsername() : user.getFullName();
        return (rank == null ? name : rank + " " + name) + " (" + user.getUsername() + ")";
    }

    /** The list without cancelled tasks (they are kept in the database but never shown), in ORDER. */
    private static List<UnitTask> sorted(List<UnitTask> list) {
        List<UnitTask> copy = new ArrayList<>(list);
        copy.removeIf(t -> t.getStatus() == Status.CANCELLED);
        copy.sort(ORDER);
        return copy;
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("[ \\t]+", " ").trim();
        return t.isEmpty() ? null : t;
    }
}
