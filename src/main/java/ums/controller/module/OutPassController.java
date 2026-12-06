package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.OutPass;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.OutPassService;
import ums.service.OutPassService.Actor;
import ums.service.OutPassService.SubmitResult;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Outpass Management. Permissions (Access screen, menu url "outpass"):
 * VIEW = open the module and see own out-passes, ADD = request an out-pass,
 * EDIT = approver (Adjt, BSM, CSM, Coy Comd; ADMIN too): pending queue, approve / reject, overdue list and all records.
 */
@Controller
@RequestMapping("outpass")
public class OutPassController {

    private static final String P = "@userAuthorizationService.isAccess('outpass',";

    @Autowired
    private OutPassService outPassService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize(P + "'VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) String tab,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                        @RequestParam(required = false) OutPass.Status status,
                        Model model) {
        boolean canAdd = authz.isAccess("outpass", "ADD");
        boolean canApprove = authz.isAccess("outpass", "EDIT");
        if (tab == null || (!canApprove && !"mine".equals(tab))) {
            tab = canApprove ? "pending" : "mine";
        }

        List<OutPass> rows = switch (tab) {
            case "pending" -> outPassService.pending();
            case "overdue" -> outPassService.overdue();
            case "records" -> outPassService.records(date, status);
            default -> {
                tab = "mine";
                yield outPassService.mine(actor().userId());
            }
        };

        model.addAttribute("tab", tab);
        model.addAttribute("rows", rows);
        model.addAttribute("canAdd", canAdd);
        model.addAttribute("canApprove", canApprove);
        model.addAttribute("now", LocalDateTime.now());
        model.addAttribute("me", actor().userId());
        model.addAttribute("filterDate", date);
        model.addAttribute("filterStatus", status);
        model.addAttribute("statuses", OutPass.Status.values());
        if (canApprove) {
            model.addAttribute("pendingCount", "pending".equals(tab) ? rows.size() : outPassService.pendingCount());
            model.addAttribute("overdueCount", "overdue".equals(tab) ? rows.size() : outPassService.overdue().size());
        }
        return "outpass/index";
    }

    @PreAuthorize(P + "'ADD')")
    @GetMapping("/new")
    public String form(Model model) {
        LocalDateTime now = LocalDateTime.now();
        model.addAttribute("outDate", now.toLocalDate());
        model.addAttribute("reasons", OutPassService.REASONS);
        model.addAttribute("today", now.toLocalDate());
        return "outpass/form";
    }

    @PreAuthorize(P + "'ADD')")
    @PostMapping("/new")
    public String submit(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate outDate,
                         @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime outTime,
                         @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime expectedReturn,
                         @RequestParam(required = false) String reason,
                         @RequestParam(required = false) String otherReason,
                         @RequestParam(defaultValue = "false") boolean confirmExtension,
                         Model model, RedirectAttributes redirect) {
        String cause = "Other".equals(reason) ? otherReason : reason;
        SubmitResult result = outPassService.submit(actor(), outDate, outTime, expectedReturn, cause, confirmExtension);

        if (result.saved() != null) {
            redirect.addFlashAttribute("flash", result.saved().isExtension()
                    ? "Time extension requested. Your out-pass will cover both times once it is approved."
                    : "Out-pass requested. It is waiting for approval (Adjt / BSM / CSM / Coy Comd).");
            redirect.addFlashAttribute("flashOk", true);
            return "redirect:/outpass?tab=mine";
        }

        model.addAttribute("outDate", outDate);
        model.addAttribute("outTime", outTime);
        model.addAttribute("expectedReturn", expectedReturn);
        model.addAttribute("reason", reason);
        model.addAttribute("otherReason", otherReason);
        model.addAttribute("reasons", OutPassService.REASONS);
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("error", result.error());
        model.addAttribute("extensionOf", result.extensionOf());
        model.addAttribute("mergedOut", result.mergedOut());
        model.addAttribute("mergedReturn", result.mergedReturn());
        return "outpass/form";
    }

    @PreAuthorize(P + "'EDIT')")
    @PostMapping("/{id}/approve")
    public String approve(@PathVariable Long id, @RequestParam(defaultValue = "pending") String back, RedirectAttributes redirect) {
        return done(outPassService.approve(id, actor()), "Out-pass approved.", back, redirect);
    }

    @PreAuthorize(P + "'EDIT')")
    @PostMapping("/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String remarks,
                         @RequestParam(defaultValue = "pending") String back, RedirectAttributes redirect) {
        return done(outPassService.reject(id, actor(), remarks), "Out-pass rejected.", back, redirect);
    }

    @PreAuthorize(P + "'VIEW')")
    @PostMapping("/{id}/arrival")
    public String arrival(@PathVariable Long id, RedirectAttributes redirect) {
        return done(outPassService.arrival(id, actor().userId()), "Return recorded. Welcome back.", "mine", redirect);
    }

    private String done(String error, String success, String back, RedirectAttributes redirect) {
        redirect.addFlashAttribute("flash", error == null ? success : error);
        redirect.addFlashAttribute("flashOk", error == null);
        String tab = switch (back) {
            case "overdue", "records", "mine" -> back;
            default -> "pending";
        };
        return "redirect:/outpass?tab=" + tab;
    }

    /** The signed-in user, read from the database so it does not depend on what the session holds. */
    private Actor actor() {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        return new Actor(user.getId(), user.getFullName(), dashboardService.rankLabel(user.getRankId()), user.getBaNo());
    }
}
