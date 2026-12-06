package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.LeaveApplication;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.LeaveService;
import ums.service.LeaveService.Actor;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;
import java.util.List;

/**
 * Leave Management. Permissions (Access screen, menu url "leave"):
 * VIEW = open the module and see own leave, ADD = apply,
 * EDIT = approver (CSM, Coy Comd, Adjt, Admin): pending queue, approve / reject, on leave today, all records.
 * Menu url "leave-monitor" VIEW (BSM) = the same lists, read only (no approve / reject).
 */
@Controller
@RequestMapping("leave")
public class LeaveController {

    @Autowired
    private LeaveService leaveService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('leave','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) String tab,
                        @RequestParam(required = false) LeaveApplication.Status status, Model model) {
        boolean canApply = authz.isAccess("leave", "ADD");
        boolean canApprove = authz.isAccess("leave", "EDIT");
        boolean canMonitor = canApprove || authz.isAccess("leave-monitor", "VIEW");
        if (tab == null || (!canMonitor && !"mine".equals(tab))) {
            tab = canMonitor ? "pending" : "mine";
        }
        List<LeaveApplication> rows = switch (tab) {
            case "pending" -> leaveService.pending();
            case "today" -> leaveService.onLeave(LocalDate.now());
            case "records" -> leaveService.records(status);
            default -> {
                tab = "mine";
                yield leaveService.mine(actor().userId());
            }
        };
        model.addAttribute("tab", tab);
        model.addAttribute("rows", rows);
        model.addAttribute("canApply", canApply);
        model.addAttribute("canApprove", canApprove);
        model.addAttribute("canMonitor", canMonitor);
        model.addAttribute("me", actor().userId());
        model.addAttribute("filterStatus", status);
        model.addAttribute("statuses", LeaveApplication.Status.values());
        if (canMonitor) {
            model.addAttribute("pendingCount", "pending".equals(tab) ? rows.size() : leaveService.pendingCount());
        }
        return "leave/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','ADD')")
    @GetMapping("/apply")
    public String form(Model model) {
        AuthUser user = currentUser();
        model.addAttribute("types", LeaveApplication.Type.values());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("fromDate", LocalDate.now());
        model.addAttribute("leaveAddress", user.getLeaveAddress());
        model.addAttribute("contactNo", user.getMobile() != null && user.getMobile().matches("0\\d{10}") ? user.getMobile() : null);
        return "leave/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','ADD')")
    @PostMapping("/apply")
    public String apply(@RequestParam(required = false) LeaveApplication.Type leaveType,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
                        @RequestParam(required = false) String reason, @RequestParam(required = false) String leaveAddress,
                        @RequestParam(required = false) String contactNo, Model model, RedirectAttributes redirect) {
        String error = leaveService.apply(actor(), leaveType, fromDate, toDate, reason, leaveAddress, contactNo);
        if (error == null) {
            redirect.addFlashAttribute("flash", "Leave applied for. It is waiting for approval.");
            redirect.addFlashAttribute("flashOk", true);
            return "redirect:/leave?tab=mine";
        }
        model.addAttribute("types", LeaveApplication.Type.values());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("leaveType", leaveType);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("reason", reason);
        model.addAttribute("leaveAddress", leaveAddress);
        model.addAttribute("contactNo", contactNo);
        model.addAttribute("error", error);
        return "leave/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','EDIT')")
    @PostMapping("/{id}/approve")
    public String approve(@PathVariable Long id, RedirectAttributes redirect) {
        return done(leaveService.approve(id, actor()), "Leave approved.", "pending", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','EDIT')")
    @PostMapping("/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String remarks, RedirectAttributes redirect) {
        return done(leaveService.reject(id, actor(), remarks), "Leave rejected.", "pending", redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','VIEW')")
    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes redirect) {
        return done(leaveService.cancel(id, actor().userId()), "Leave application cancelled.", "mine", redirect);
    }

    private String done(String error, String success, String tab, RedirectAttributes redirect) {
        redirect.addFlashAttribute("flash", error == null ? success : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/leave?tab=" + tab;
    }

    private AuthUser currentUser() {
        return authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
    }

    private Actor actor() {
        AuthUser user = currentUser();
        String number = user.getBaNo() != null && !user.getBaNo().isBlank() ? user.getBaNo() : user.getUsername();
        return new Actor(user.getId(), user.getFullName(), dashboardService.rankLabel(user.getRankId()), number);
    }
}
