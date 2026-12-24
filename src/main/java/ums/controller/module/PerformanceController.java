package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.CourseResult;
import ums.model.auth.AuthUser;
import ums.service.AprService;
import ums.service.CourseResultService;
import ums.service.TaskPerformanceService;
import ums.service.TaskPerformanceService.Group;
import ums.service.TaskPerformanceService.Source;
import ums.service.UnitTaskService;
import ums.service.auth.AuthUserService;

import java.time.LocalDate;

/**
 * Performance (menu url "performance"), three parts:
 * Performance Report (officer level only): the top 10 JCOs / NCOs / Snks / NCs by overall rating (tasks and courses,
 * TaskPerformanceService) with profile photos. Course Results has the course ranking in a pop-up (top 5, view more).
 * Course Results: the Trg Clk (also SuperAdmin and Admin) enters and deletes members' course results; their points
 * count in the overall rating (CourseResultService). APR: every member's APR grade by year from the master sheet, with
 * filters (AprService). Course Results and APR are seen by the Trg Clk, SuperAdmin, Admin and the officer level.
 */
@Controller
@RequestMapping("performance")
public class PerformanceController {

    @Autowired
    private CourseResultService courseService;
    @Autowired
    private AprService aprService;
    @Autowired
    private UnitTaskService taskService;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private TaskPerformanceService performanceService;

    /** Performance Report for the officer level; the Trg Clk goes to Course Results. */
    @GetMapping
    public String report(@RequestParam(required = false) String group,
                         @RequestParam(required = false) Long rank,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                         Model model) {
        requireView();
        if (!taskService.isCurrentUserOfficerLevel()) return "redirect:/performance/courses";
        Group g = parseGroup(group);
        if (from != null && to != null && from.isAfter(to)) {
            LocalDate x = from;
            from = to;
            to = x;
        }
        model.addAttribute("tab", "report");
        model.addAttribute("groups", Group.values());
        model.addAttribute("group", g == null ? null : g.name());
        model.addAttribute("ranks", performanceService.ranks(g));
        model.addAttribute("rank", rank);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("top", performanceService.top(10, g, rank, from, to, Source.ALL));
        model.addAttribute("minForTop", TaskPerformanceService.MIN_RATED_FOR_TOP);
        return "performance/report";
    }

    /** One member's record (tasks, courses or both) for promotion boards: officer level only. */
    @GetMapping("/member/{userId}")
    public String member(@PathVariable Long userId, @RequestParam(required = false) String source,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                         Model model, RedirectAttributes redirect) {
        if (!taskService.isCurrentUserOfficerLevel()) throw new AccessDeniedException("The performance report is for officers only.");
        Source s = Source.parse(source);
        TaskPerformanceService.MemberReport report = performanceService.member(userId, from, to, s).orElse(null);
        if (report == null) {
            redirect.addFlashAttribute("flash", "No such JCO / NCO / OR / NC.");
            redirect.addFlashAttribute("flashOk", false);
            return "redirect:/performance";
        }
        model.addAttribute("r", report.row());
        model.addAttribute("tasks", report.tasks());
        model.addAttribute("courses", report.courses());
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("source", s.name());
        model.addAttribute("memberUrl", "/performance/member/" + userId);
        model.addAttribute("backUrl", "/performance");
        return "task/performance-member";
    }

    @GetMapping("/courses")
    public String courses(Model model) {
        boolean canEnter = requireView();
        model.addAttribute("tab", "courses");
        model.addAttribute("canEnter", canEnter);
        java.util.List<CourseResult> rows = courseService.recent();
        model.addAttribute("rows", rows);
        model.addAttribute("memberRanks", courseService.memberRanks(rows));
        model.addAttribute("results", CourseResult.Result.values());
        model.addAttribute("courseRanking", performanceService.ranking(Source.COURSE, 1));
        if (canEnter) {
            model.addAttribute("members", taskService.members());
            model.addAttribute("today", LocalDate.now());
        }
        return "performance/courses";
    }

    @GetMapping("/apr")
    public String apr(Model model) {
        model.addAttribute("canEnter", requireView());
        model.addAttribute("tab", "apr");
        model.addAttribute("table", aprService.table());
        model.addAttribute("grades", AprService.GRADES);
        return "performance/apr";
    }

    @PostMapping("/courses")
    public String add(@RequestParam(required = false) String member,
                      @RequestParam(required = false) String courseName,
                      @RequestParam(required = false) String institution,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate completedOn,
                      @RequestParam(required = false) CourseResult.Result result,
                      @RequestParam(required = false) String remark,
                      RedirectAttributes redirect) {
        requireEnter();
        String error = courseService.add(currentUser().getId(), member, courseName, institution, completedOn, result, remark);
        redirect.addFlashAttribute("flash", error == null ? "Course result saved." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        if (error != null) {
            // keep what was typed
            redirect.addFlashAttribute("fMember", member);
            redirect.addFlashAttribute("fCourse", courseName);
            redirect.addFlashAttribute("fInstitution", institution);
            redirect.addFlashAttribute("fDate", completedOn);
            redirect.addFlashAttribute("fResult", result == null ? null : result.name());
            redirect.addFlashAttribute("fRemark", remark);
        }
        return "redirect:/performance/courses";
    }

    @PostMapping("/courses/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        requireEnter();
        String error = courseService.delete(id);
        redirect.addFlashAttribute("flash", error == null ? "Course result deleted." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/performance/courses";
    }

    /** Throws for anyone who may not open Performance; returns whether they may also enter course results. */
    private boolean requireView() {
        boolean canEnter = courseService.canCurrentUserEnter();
        if (!canEnter && !taskService.isCurrentUserOfficerLevel()) throw new AccessDeniedException("Performance is for officers and the Trg Clk.");
        return canEnter;
    }

    private void requireEnter() {
        if (!courseService.canCurrentUserEnter()) throw new AccessDeniedException("Only the Trg Clk enters course results.");
    }

    private static Group parseGroup(String group) {
        if (group == null || group.isBlank()) return null;
        try {
            return Group.valueOf(group.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private AuthUser currentUser() {
        return authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
    }
}
