package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.UnitTask;
import ums.model.UnitTask.Priority;
import ums.model.UnitTask.Status;
import ums.model.auth.AuthUser;
import ums.repo.UnitTaskRepository;
import ums.repo.auth.AuthUserRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Tasks: a giver (task ADD) assigns a task to a member by username; the assignee starts and finishes it; the giver
 * can cancel it. Both sides are told under the bell.
 */
@Service
public class UnitTaskService {

    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    @Autowired
    private UnitTaskRepository repository;
    @Autowired
    private AuthUserRepository users;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private DashboardService dashboardService;

    /** The person acting: user id and "rank name". */
    public record Actor(Long userId, String name) { }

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
    public long activeCount(Long userId) {
        return repository.countByAssignedToAndStatusIn(userId, List.of(Status.OPEN, Status.IN_PROGRESS));
    }

    /** Gives a task to the member with this username (army / BA no). Returns an error or null. */
    @Transactional
    public String create(Actor giver, String title, String details, String assigneeUsername, LocalDate due, Priority priority) {
        String t = clean(title), d = clean(details), who = clean(assigneeUsername);
        if (t == null || who == null) return "Task and assignee are required.";
        if (t.length() > 200) return "The task can be at most 200 characters.";
        if (d != null && d.length() > 1000) return "The details can be at most 1000 characters.";
        if (due != null && due.isBefore(LocalDate.now())) return "The due date cannot be in the past.";
        AuthUser assignee = users.findByUsername(who);
        if (assignee == null) return "No user with username \"" + who + "\".";
        if (!Boolean.TRUE.equals(assignee.getEnabled())) return assignee.getUsername() + " is not an active user.";

        UnitTask task = new UnitTask();
        task.setTitle(t);
        task.setDetails(d);
        task.setAssignedTo(assignee.getId());
        task.setAssignedName(displayName(assignee));
        task.setCreatedBy(giver.userId());
        task.setCreatedByName(giver.name());
        task.setDueDate(due);
        task.setPriority(priority == null ? Priority.MEDIUM : priority);
        task.setStatus(Status.OPEN);
        task.setCreatedAt(LocalDateTime.now());
        repository.save(task);
        if (!assignee.getId().equals(giver.userId())) {
            notificationService.notifyUser(assignee.getId(), "New task",
                    t + " · from " + giver.name() + (due == null ? "" : " · due " + due.format(DUE)), "/task?tab=mine");
        }
        return null;
    }

    /** The assignee starts the task. */
    @Transactional
    public String start(Long id, Long userId) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getAssignedTo().equals(userId)) return "Only the assignee can start this task.";
        if (task.getStatus() != Status.OPEN) return "Only an open task can be started.";
        task.setStatus(Status.IN_PROGRESS);
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        return null;
    }

    /** The assignee finishes the task, with an optional note; the giver is told. */
    @Transactional
    public String done(Long id, Long userId, String note) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getAssignedTo().equals(userId)) return "Only the assignee can finish this task.";
        if (!task.isActive()) return "This task is already " + task.getStatus().getLabel().toLowerCase(Locale.ROOT) + ".";
        String n = clean(note);
        task.setStatus(Status.DONE);
        task.setNote(n == null ? null : (n.length() > 500 ? n.substring(0, 500) : n));
        task.setCompletedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        if (!task.getCreatedBy().equals(userId)) {
            notificationService.notifyUser(task.getCreatedBy(), "Task done",
                    task.getTitle() + " · by " + task.getAssignedName() + (task.getNote() == null ? "" : " · " + task.getNote()), "/task?tab=given");
        }
        return null;
    }

    /** The giver (or someone who sees all tasks) cancels a task that is not done; the assignee is told. */
    @Transactional
    public String cancel(Long id, Long userId, boolean canManageAll) {
        UnitTask task = repository.findById(id).orElse(null);
        if (task == null) return "Task not found.";
        if (!task.getCreatedBy().equals(userId) && !canManageAll) return "Only the person who gave the task can cancel it.";
        if (!task.isActive()) return "This task is already " + task.getStatus().getLabel().toLowerCase(Locale.ROOT) + ".";
        task.setStatus(Status.CANCELLED);
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
        if (!task.getAssignedTo().equals(userId)) {
            notificationService.notifyUser(task.getAssignedTo(), "Task cancelled", task.getTitle(), "/task?tab=mine");
        }
        return null;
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

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("[ \\t]+", " ").trim();
        return t.isEmpty() ? null : t;
    }
}
