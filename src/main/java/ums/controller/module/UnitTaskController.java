package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.UnitTask;
import ums.model.UnitTaskPhoto;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.TaskPerformanceService;
import ums.service.TaskPerformanceService.Group;
import ums.service.UnitTaskService;
import ums.service.UnitTaskService.Actor;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Task Management (menu url "task"): VIEW = own tasks (start, progress updates, done), EDIT = see, edit and cancel every
 * task. Giving, editing, cancelling and rating tasks, and the performance report, are for the officer level only
 * (UnitTaskService.isOfficerLevel: officers by rank, SuperAdmin, Admin, Adjt, Coy Comd), not for JCOs; tasks go to JCOs,
 * NCOs, ORs and NCs. The giver rates a done task 1-5; the assignee never sees the rating. Each task has a page with its
 * history.
 */
@Controller
@RequestMapping("task")
public class UnitTaskController {

    @Autowired
    private UnitTaskService taskService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;
    @Autowired
    private TaskPerformanceService performanceService;

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) String tab, @RequestParam(required = false) String cat, Model model) {
        boolean canGive = officerLevel();
        boolean canSeeAll = authz.isAccess("task", "EDIT");
        Actor me = actor();
        if (tab == null || ("given".equals(tab) && !canGive) || ("all".equals(tab) && !canSeeAll)) tab = "mine";
        List<UnitTask> rows = switch (tab) {
            case "given" -> taskService.givenBy(me.userId());
            case "all" -> taskService.all();
            default -> taskService.assignedTo(me.userId());
        };
        UnitTask.Category category = null;
        if (!"mine".equals(tab) && cat != null) {
            try {
                category = UnitTask.Category.valueOf(cat);
            } catch (IllegalArgumentException ignored) {
                // unknown filter: show all
            }
        }
        model.addAttribute("tab", tab);
        model.addAttribute("cat", category == null ? null : category.name());
        model.addAttribute("categories", UnitTask.Category.values());
        model.addAttribute("rows", UnitTaskService.ofCategory(rows, category));
        model.addAttribute("me", me.userId());
        model.addAttribute("canGive", canGive);
        model.addAttribute("canSeeAll", canSeeAll);
        model.addAttribute("activeMine", taskService.activeCount(me.userId()));
        // ratings: never on My Tasks (the assignee must not see them); given / all tabs are officer level only
        model.addAttribute("showRating", canGive && !"mine".equals(tab));
        if (officerLevel()) {
            model.addAttribute("taskRanking", performanceService.ranking(TaskPerformanceService.Source.TASK, TaskPerformanceService.MIN_RATED_FOR_TOP));
            model.addAttribute("minForTop", TaskPerformanceService.MIN_RATED_FOR_TOP);
        }
        return "task/index";
    }

    /**
     * One task with its history: open to the assignee, the giver, those who see all tasks and the officer level (for
     * the performance report). The rating is shown to the giver and the officer level, never to the assignee.
     */
    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        UnitTask task = taskService.find(id).orElse(null);
        Actor me = actor();
        boolean canSeeAll = authz.isAccess("task", "EDIT");
        boolean officer = officerLevel();
        if (task == null || !(task.getAssignedTo().equals(me.userId()) || task.getCreatedBy().equals(me.userId()) || canSeeAll || officer)) {
            return done("Task not found.", null, "mine", redirect);
        }
        boolean isAssignee = task.getAssignedTo().equals(me.userId());
        boolean isGiver = task.getCreatedBy().equals(me.userId()) && officer;
        model.addAttribute("t", task);
        model.addAttribute("history", taskService.history(id));
        model.addAttribute("photoIds", taskService.photoIds(id));
        model.addAttribute("maxPhotos", UnitTaskService.MAX_PHOTOS);
        model.addAttribute("isAssignee", isAssignee);
        model.addAttribute("canManage", task.isActive() && (isGiver || (canSeeAll && officer)));
        model.addAttribute("showRating", !isAssignee && officer);
        model.addAttribute("canRate", !isAssignee && isGiver && task.getStatus() == UnitTask.Status.DONE);
        return "task/view";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @GetMapping("/new")
    public String form(Model model, RedirectAttributes redirect) {
        if (!officerLevel()) return done("Only officers can give tasks.", null, "mine", redirect);
        formModel(model);
        return "task/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/new")
    public String create(@RequestParam(required = false) String title, @RequestParam(required = false) String details,
                         @RequestParam(required = false) List<String> assignees,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                         @RequestParam(required = false) UnitTask.Priority priority, Model model, RedirectAttributes redirect) {
        if (!officerLevel()) return done("Only officers can give tasks.", null, "mine", redirect);
        String error = taskService.create(actor(), title, details, assignees, dueDate, priority);
        if (error == null) {
            int n = assignees == null ? 0 : assignees.size();
            return done(null, n > 1 ? "Task given to " + n + " members." : "Task given.", "given", redirect);
        }
        formModel(model);
        model.addAttribute("title", title);
        model.addAttribute("details", details);
        model.addAttribute("chosen", assignees == null ? List.of() : assignees);
        model.addAttribute("dueDate", dueDate);
        model.addAttribute("priority", priority);
        model.addAttribute("error", error);
        return "task/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/{id}/edit")
    public String edit(@PathVariable Long id, @RequestParam(required = false) String title, @RequestParam(required = false) String details,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                       @RequestParam(required = false) UnitTask.Priority priority, RedirectAttributes redirect) {
        if (!officerLevel()) return back(id, "Only officers can edit tasks.", null, redirect);
        String error = taskService.edit(id, actor(), authz.isAccess("task", "EDIT"), title, details, dueDate, priority);
        return back(id, error, "Task changed.", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/{id}/start")
    public String start(@PathVariable Long id, @RequestParam(required = false) String from, RedirectAttributes redirect) {
        String error = taskService.start(id, actor());
        return "view".equals(from) ? back(id, error, "Task started.", redirect) : done(error, "Task started.", "mine", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/{id}/update")
    public String update(@PathVariable Long id, @RequestParam(required = false) Integer progress,
                         @RequestParam(required = false) String note, RedirectAttributes redirect) {
        String error = taskService.update(id, actor(), progress, note);
        return back(id, error, progress != null && progress == 100 ? "Task done." : "Update saved.", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/{id}/done")
    public String finish(@PathVariable Long id, @RequestParam(required = false) String note,
                         @RequestParam(required = false) List<MultipartFile> photos,
                         @RequestParam(required = false) String from, RedirectAttributes redirect) {
        String error = taskService.done(id, actor(), note, photos);
        return "view".equals(from) ? back(id, error, "Task done.", redirect) : done(error, "Task done.", "mine", redirect);
    }

    /** The giver gives more time: a later due date with a reason (officer level). */
    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/{id}/extend")
    public String extend(@PathVariable Long id,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                         @RequestParam(required = false) String reason, RedirectAttributes redirect) {
        if (!officerLevel()) return back(id, "Only officers can extend tasks.", null, redirect);
        String error = taskService.extend(id, actor(), authz.isAccess("task", "EDIT"), dueDate, reason);
        return back(id, error, "Deadline extended. The member is told.", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, @RequestParam(defaultValue = "given") String back,
                         @RequestParam(required = false) String reason, RedirectAttributes redirect) {
        if (!officerLevel()) return back(id, "Only officers can cancel tasks.", null, redirect);
        String error = taskService.cancel(id, actor(), authz.isAccess("task", "EDIT"), reason);
        if (error != null && "view".equals(back)) return back(id, error, null, redirect);
        // a cancelled task is no longer shown: back to the list
        return done(error, "Task cancelled and removed from the lists.", "all".equals(back) ? "all" : "given", redirect);
    }

    /** A completion photo (thumb=true: the 480 px one), for whoever may open its task. */
    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @GetMapping("/photo/{photoId}")
    public ResponseEntity<byte[]> photo(@PathVariable Long photoId, @RequestParam(defaultValue = "false") boolean thumb) {
        UnitTaskPhoto p = taskService.photo(photoId).orElse(null);
        UnitTask task = p == null ? null : taskService.find(p.getTaskId()).orElse(null);
        Actor me = actor();
        if (task == null || !(task.getAssignedTo().equals(me.userId()) || task.getCreatedBy().equals(me.userId())
                || authz.isAccess("task", "EDIT") || officerLevel())) {
            return ResponseEntity.notFound().build();
        }
        byte[] bytes = thumb && p.getThumb() != null ? p.getThumb() : p.getData();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(p.getContentType()))
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePrivate())
                .body(bytes);
    }

    /** The giver rates a done task 1-5 with an optional remark (can be changed). */
    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/{id}/rate")
    public String rate(@PathVariable Long id, @RequestParam(required = false) Integer rating,
                       @RequestParam(required = false) String remark, RedirectAttributes redirect) {
        if (!officerLevel()) return back(id, "Only the officer who gave the task can rate it.", null, redirect);
        String error = taskService.rate(id, actor(), rating, remark);
        return back(id, error, "Rating saved.", redirect);
    }

    /**
     * Task performance report (officer level only): JCOs, NCOs, Snks and NCs ranked by the average rating of their tasks
     * only (course results are in the Performance module), filtered by group, rank and the period the tasks were given in.
     */
    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @GetMapping("/performance")
    public String performance(@RequestParam(required = false) String group, @RequestParam(required = false) Long rank,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                              Model model, RedirectAttributes redirect) {
        if (!officerLevel()) return done("The performance report is for officers only.", null, "mine", redirect);
        Group g = parseGroup(group);
        if (from != null && to != null && from.isAfter(to)) {
            LocalDate x = from;
            from = to;
            to = x;
        }
        model.addAttribute("groups", Group.values());
        model.addAttribute("group", g == null ? null : g.name());
        model.addAttribute("ranks", performanceService.ranks(g));
        model.addAttribute("rank", rank);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("rows", performanceService.report(g, rank, from, to, TaskPerformanceService.Source.TASK));
        model.addAttribute("taskRanking", performanceService.ranking(TaskPerformanceService.Source.TASK, TaskPerformanceService.MIN_RATED_FOR_TOP));
        model.addAttribute("minForTop", TaskPerformanceService.MIN_RATED_FOR_TOP);
        return "task/performance";
    }

    /** One member's tasks with completion reports and ratings, for promotion boards (officer level only). */
    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @GetMapping("/performance/{userId}")
    public String performanceMember(@PathVariable Long userId,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                    Model model, RedirectAttributes redirect) {
        if (!officerLevel()) return done("The performance report is for officers only.", null, "mine", redirect);
        TaskPerformanceService.MemberReport report = performanceService.member(userId, from, to, TaskPerformanceService.Source.TASK).orElse(null);
        if (report == null) {
            redirect.addFlashAttribute("flash", "No such JCO / NCO / OR / NC.");
            redirect.addFlashAttribute("flashOk", false);
            return "redirect:/task/performance";
        }
        model.addAttribute("r", report.row());
        model.addAttribute("tasks", report.tasks());
        model.addAttribute("courses", report.courses());
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("source", TaskPerformanceService.Source.TASK.name());
        model.addAttribute("memberUrl", "/task/performance/" + userId);
        model.addAttribute("backUrl", "/task/performance");
        return "task/performance-member";
    }

    private static Group parseGroup(String group) {
        if (group == null || group.isBlank()) return null;
        try {
            return Group.valueOf(group);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void formModel(Model model) {
        model.addAttribute("priorities", UnitTask.Priority.values());
        model.addAttribute("categories", java.util.Arrays.stream(UnitTask.Category.values()).filter(UnitTaskService::canBeAssigned).toList());
        model.addAttribute("members", taskService.members());
        model.addAttribute("today", LocalDate.now());
        if (!model.containsAttribute("chosen")) model.addAttribute("chosen", List.of());
    }

    private String back(Long id, String error, String success, RedirectAttributes redirect) {
        redirect.addFlashAttribute("flash", error == null ? success : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/task/" + id;
    }

    private String done(String error, String success, String tab, RedirectAttributes redirect) {
        redirect.addFlashAttribute("flash", error == null ? success : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/task?tab=" + tab;
    }

    private AuthUser currentUser() {
        return authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
    }

    /** Officers by rank and officers' role accounts: they give and rate tasks and see the performance report. */
    private boolean officerLevel() {
        return taskService.isCurrentUserOfficerLevel();
    }

    private Actor actor() {
        AuthUser user = currentUser();
        String rank = dashboardService.rankLabel(user.getRankId());
        return new Actor(user.getId(), rank == null ? user.getFullName() : rank + " " + user.getFullName());
    }
}
