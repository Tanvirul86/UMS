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
 * Task Management (menu url "task"): VIEW = own tasks (start / done), ADD = give tasks,
 * EDIT = see and cancel every task.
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
    public String index(@RequestParam(required = false) String tab, Model model) {
        boolean canGive = authz.isAccess("task", "ADD");
        boolean canSeeAll = authz.isAccess("task", "EDIT");
        Actor me = actor();
        if (tab == null || ("given".equals(tab) && !canGive) || ("all".equals(tab) && !canSeeAll)) tab = "mine";
        List<UnitTask> rows = switch (tab) {
            case "given" -> taskService.givenBy(me.userId());
            case "all" -> taskService.all();
            default -> taskService.assignedTo(me.userId());
        };
        model.addAttribute("tab", tab);
        model.addAttribute("rows", rows);
        model.addAttribute("me", me.userId());
        model.addAttribute("canGive", canGive);
        model.addAttribute("canSeeAll", canSeeAll);
        model.addAttribute("activeMine", taskService.activeCount(me.userId()));
        return "task/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','ADD')")
    @GetMapping("/new")
    public String form(Model model) {
        model.addAttribute("priorities", UnitTask.Priority.values());
        model.addAttribute("today", LocalDate.now());
        return "task/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','ADD')")
    @PostMapping("/new")
    public String create(@RequestParam(required = false) String title, @RequestParam(required = false) String details,
                         @RequestParam(required = false) String assignee,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                         @RequestParam(required = false) UnitTask.Priority priority, Model model, RedirectAttributes redirect) {
        String error = taskService.create(actor(), title, details, assignee, dueDate, priority);
        if (error == null) return done(null, "Task given.", "given", redirect);
        model.addAttribute("priorities", UnitTask.Priority.values());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("title", title);
        model.addAttribute("details", details);
        model.addAttribute("assignee", assignee);
        model.addAttribute("dueDate", dueDate);
        model.addAttribute("priority", priority);
        model.addAttribute("error", error);
        return "task/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/{id}/start")
    public String start(@PathVariable Long id, RedirectAttributes redirect) {
        return done(taskService.start(id, actor().userId()), "Task started.", "mine", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @PostMapping("/{id}/done")
    public String finish(@PathVariable Long id, @RequestParam(required = false) String note, RedirectAttributes redirect) {
        return done(taskService.done(id, actor().userId(), note), "Task done.", "mine", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','ADD')")
    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, @RequestParam(defaultValue = "given") String back, RedirectAttributes redirect) {
        String tab = "all".equals(back) ? "all" : "given";
        return done(taskService.cancel(id, actor().userId(), authz.isAccess("task", "EDIT")), "Task cancelled.", tab, redirect);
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
