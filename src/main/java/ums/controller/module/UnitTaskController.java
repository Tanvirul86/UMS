package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.UnitTask;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.UnitTaskService;
import ums.service.UnitTaskService.Actor;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;
import java.util.List;

/**
 * Task Management (menu url "task"): VIEW = own tasks (start, progress updates, done), ADD = give tasks to officers,
 * JCOs and ORs (and edit / cancel them), EDIT = see, edit and cancel every task. Each task has a page with its history.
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

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) String tab, @RequestParam(required = false) String cat, Model model) {
        boolean canGive = authz.isAccess("task", "ADD");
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
        return "task/index";
    }

    /** One task with its history: open to the assignee, the giver and those who see all tasks. */
    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        UnitTask task = taskService.find(id).orElse(null);
        Actor me = actor();
        boolean canSeeAll = authz.isAccess("task", "EDIT");
        if (task == null || !(task.getAssignedTo().equals(me.userId()) || task.getCreatedBy().equals(me.userId()) || canSeeAll)) {
            return done("Task not found.", null, "mine", redirect);
        }
        boolean isGiver = task.getCreatedBy().equals(me.userId()) && authz.isAccess("task", "ADD");
        model.addAttribute("t", task);
        model.addAttribute("history", taskService.history(id));
        model.addAttribute("isAssignee", task.getAssignedTo().equals(me.userId()));
        model.addAttribute("canManage", task.isActive() && (isGiver || canSeeAll));
        return "task/view";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','ADD')")
    @GetMapping("/new")
    public String form(Model model) {
        formModel(model);
        return "task/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','ADD')")
    @PostMapping("/new")
    public String create(@RequestParam(required = false) String title, @RequestParam(required = false) String details,
                         @RequestParam(required = false) List<String> assignees,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                         @RequestParam(required = false) UnitTask.Priority priority, Model model, RedirectAttributes redirect) {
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

    @PreAuthorize("@userAuthorizationService.isAccess('task','ADD')")
    @PostMapping("/{id}/edit")
    public String edit(@PathVariable Long id, @RequestParam(required = false) String title, @RequestParam(required = false) String details,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                       @RequestParam(required = false) UnitTask.Priority priority, RedirectAttributes redirect) {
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
                         @RequestParam(required = false) String from, RedirectAttributes redirect) {
        String error = taskService.done(id, actor(), note);
        return "view".equals(from) ? back(id, error, "Task done.", redirect) : done(error, "Task done.", "mine", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','ADD')")
    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, @RequestParam(defaultValue = "given") String back,
                         @RequestParam(required = false) String reason, RedirectAttributes redirect) {
        String error = taskService.cancel(id, actor(), authz.isAccess("task", "EDIT"), reason);
        if ("view".equals(back)) return back(id, error, "Task cancelled.", redirect);
        return done(error, "Task cancelled.", "all".equals(back) ? "all" : "given", redirect);
    }

    private void formModel(Model model) {
        model.addAttribute("priorities", UnitTask.Priority.values());
        model.addAttribute("categories", UnitTask.Category.values());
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

    private Actor actor() {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        return new Actor(user.getId(), rank == null ? user.getFullName() : rank + " " + user.getFullName());
    }
}
