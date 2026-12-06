package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.Rank;
import ums.model.UnitTask;
import ums.model.UnitTask.Category;
import ums.model.UnitTask.Priority;
import ums.model.UnitTask.Status;
import ums.model.UnitTaskUpdate;
import ums.model.UnitTaskUpdate.Kind;
import ums.model.auth.AuthUser;
import ums.repo.RankRepository;
import ums.repo.UnitTaskRepository;
import ums.repo.UnitTaskUpdateRepository;
import ums.repo.auth.AuthUserRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Tasks for officers, JCOs and ORs: a giver (task ADD) assigns a task to one or more members; each assignee starts
 * it, posts progress updates (percent and note) and finishes it; the giver can edit or cancel it. Every step is kept
 * as a UnitTaskUpdate, and the other side is told under the bell.
 */
@Service
public class UnitTaskService {

    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
    public static final int MAX_ASSIGNEES = 50;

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

    /** The person acting: user id and "rank name". */
    public record Actor(Long userId, String name) { }

    /** A member that a task can be given to (assignee picker). */
    public record Member(String username, String label, Category category) { }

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

    /** Active members for the assignee picker: officers first, then JCOs, ORs and NCs, each by rank and name. */
    @Transactional(readOnly = true)
    public List<Member> members() {
        Map<Long, Rank> rankById = new HashMap<>();
        ranks.findAll().forEach(r -> rankById.put(r.getId(), r));
        List<AuthUser> list = new ArrayList<>(users.findByEnabledTrue());
        list.sort(Comparator.comparing((AuthUser u) -> category(rankById.get(u.getRankId())))
                .thenComparing(u -> rankOrder(rankById.get(u.getRankId())))
                .thenComparing(u -> u.getFullName() == null ? u.getUsername() : u.getFullName(), String.CASE_INSENSITIVE_ORDER));
        List<Member> out = new ArrayList<>();
        for (AuthUser u : list) out.add(new Member(u.getUsername(), displayName(u), category(rankById.get(u.getRankId()))));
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

    /** The assignee reports progress (percent and / or a note); an open task becomes in progress. The giver is told. */
    @Transactional
    public String update(Long id, Actor actor, Integer progress, String note) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getAssignedTo().equals(actor.userId())) return "Only the assignee can update this task.";
        if (!task.isActive()) return "This task is already " + task.getStatus().getLabel().toLowerCase(Locale.ROOT) + ".";
        String n = cut(clean(note), 500);
        if (progress != null && (progress < 0 || progress > 100)) return "Progress must be between 0 and 100%.";
        if (n == null && (progress == null || progress.equals(task.getProgress()))) return "Write what was done, or change the progress.";
        if (progress != null && progress == 100) return done(id, actor, n);
        if (progress != null) task.setProgress(progress);
        if (n != null) task.setLastUpdate(n);
        task.setStatus(Status.IN_PROGRESS);
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        log(task, Kind.UPDATE, task.getProgress(), n, actor);
        if (!task.getCreatedBy().equals(actor.userId())) {
            notificationService.notifyUser(task.getCreatedBy(), "Task update",
                    task.getTitle() + " · " + task.getProgressValue() + "% · " + task.getAssignedName() + (n == null ? "" : " · " + n), "/task/" + id);
        }
        return null;
    }

    /** The assignee finishes the task, with an optional note; the giver is told. */
    @Transactional
    public String done(Long id, Actor actor, String note) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getAssignedTo().equals(actor.userId())) return "Only the assignee can finish this task.";
        if (!task.isActive()) return "This task is already " + task.getStatus().getLabel().toLowerCase(Locale.ROOT) + ".";
        String n = cut(clean(note), 500);
        task.setStatus(Status.DONE);
        task.setProgress(100);
        task.setNote(n);
        task.setCompletedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        log(task, Kind.DONE, 100, n, actor);
        if (!task.getCreatedBy().equals(actor.userId())) {
            notificationService.notifyUser(task.getCreatedBy(), "Task done",
                    task.getTitle() + " · by " + task.getAssignedName() + (n == null ? "" : " · " + n), "/task/" + id);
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

    private static List<UnitTask> sorted(List<UnitTask> list) {
        List<UnitTask> copy = new ArrayList<>(list);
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
