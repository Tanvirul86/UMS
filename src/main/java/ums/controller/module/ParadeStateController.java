package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.ParadeReport;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.LeaveService;
import ums.service.ParadeLayout;
import ums.service.ParadeStateService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Parade State (menu url "parade-state"): the daily morning parade state (দৈনিক মর্নিং প্যারেড বিবরণী).
 * VIEW = see a day's state (everyone), EDIT = update it. Today's totals feed the dashboard's Held / Present / Absent.
 */
@Controller
@RequestMapping("parade-state")
public class ParadeStateController {

    @Autowired
    private ParadeStateService paradeStateService;
    @Autowired
    private LeaveService leaveService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('parade-state','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        ParadeReport report = paradeStateService.report(day).orElse(null);
        Map<String, String> custom = report == null ? Map.of() : paradeStateService.customRows(day);
        layout(model, day, custom);
        model.addAttribute("report", report);
        // without a report the empty form is shown, so everyone sees what the parade state holds
        model.addAttribute("grid", ParadeStateService.grid(report == null ? Map.of() : paradeStateService.values(day), ParadeLayout.rows(custom)));
        model.addAttribute("recent", paradeStateService.recentDates());
        model.addAttribute("canEdit", authz.isAccess("parade-state", "EDIT"));
        return "parade-state/index";
    }

    /** A day without a state starts from the last reported day's numbers and added rows. */
    @PreAuthorize("@userAuthorizationService.isAccess('parade-state','EDIT')")
    @GetMapping("/edit")
    public String edit(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        LocalDate source = day;
        if (paradeStateService.report(day).isEmpty()) {
            Optional<LocalDate> previous = paradeStateService.previousDate(day);
            source = previous.orElse(null);
            model.addAttribute("copiedFrom", source);
        }
        Map<String, String> values = new HashMap<>();
        paradeStateService.values(source).forEach((k, v) -> values.put(k, String.valueOf(v)));
        layout(model, day, paradeStateService.customRows(source));
        model.addAttribute("values", values);
        model.addAttribute("approvedLeave", leaveService.onLeave(day).size());
        return "parade-state/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('parade-state','EDIT')")
    @PostMapping("/edit")
    public String save(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam Map<String, String> form, Model model, RedirectAttributes redirect) {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = rank == null ? user.getFullName() : rank + " " + user.getFullName();
        String error = paradeStateService.save(date, form, name);
        if (error != null) {
            Map<String, String> values = new HashMap<>();
            form.forEach((k, v) -> {
                if (k.startsWith("v.")) values.put(k.substring(2).replaceFirst("\\.", "|"), v);
            });
            LocalDate day = date == null ? LocalDate.now() : date;
            layout(model, day, ParadeStateService.customRows(form));
            model.addAttribute("values", values);
            model.addAttribute("approvedLeave", leaveService.onLeave(day).size());
            model.addAttribute("error", error);
            return "parade-state/form";
        }
        redirect.addFlashAttribute("flash", "Parade state saved.");
        return "redirect:/parade-state?date=" + date;
    }

    private void layout(Model model, LocalDate day, Map<String, String> customRows) {
        model.addAttribute("day", day);
        model.addAttribute("groups", ParadeLayout.GROUPS);
        model.addAttribute("columns", ParadeLayout.COLUMNS);
        model.addAttribute("totals", ParadeLayout.TOTALS);
        model.addAttribute("rows", ParadeLayout.rows(customRows));
    }
}
