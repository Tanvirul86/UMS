package ums.module.paradestate;

import ums.module.manpower.CoyAccess;

import ums.auth.model.AuthUser;
import ums.auth.service.AuthUserService;
import ums.auth.service.UserAuthorizationService;
import ums.dashboard.DashboardService;
import ums.module.dutyallot.DutyAllotService;
import ums.module.leave.LeaveService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.module.dutyallot.DutyAllotService.ParadeFill;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Parade State (menu url "parade-state"): the daily morning parade state (দৈনিক মর্নিং প্যারেড বিবরণী).
 * VIEW = see a day's state (everyone), EDIT = update it. Today's totals feed the dashboard's Held / Present / Absent.
 */
@Controller
@RequestMapping("parade-state")
public class ParadeStateController {

    @Autowired
    private CoyAccess coyAccess;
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
    @Autowired
    private DutyAllotService dutyAllotService;
    @Autowired
    private ParadeSyncService paradeSyncService;

    @PreAuthorize("@userAuthorizationService.isAccess('parade-state','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        ParadeReport report = paradeStateService.report(day).orElse(null);
        Map<String, String> custom = report == null ? Map.of() : paradeStateService.customRows(day);
        layout(model, day, custom);
        model.addAttribute("report", report);
        Map<String, Integer> values = paradeStateService.values(report == null ? null : day);
        if (report == null) {
            // not reported yet: shown (not saved) with the duty rows from the Duty Allotment, the leave rows from
            // approved leave and প্যারেডে হাজির = the rest, so the day's duty is seen before anyone reports it
            Map<String, String> preview = new HashMap<>();
            paradeSyncService.apply(day, preview);
            preview.forEach((k, v) -> values.put(k, Integer.parseInt(v)));
            model.addAttribute("preview", !preview.isEmpty());
        }
        model.addAttribute("grid", ParadeStateService.grid(values, ParadeLayout.rows(custom)));
        model.addAttribute("recent", paradeStateService.recentDates());
        model.addAttribute("canEdit", authz.isAccess("parade-state", "EDIT"));
        return "parade-state/index";
    }

    /**
     * A day without a state starts from the last reported day's numbers and added rows, with the duty rows from the
     * day's duty allotment, the leave rows from approved leave and প্যারেডে হাজির = what is left of the held strength
     * (fill). fill=true does the same for a day already reported.
     */
    @PreAuthorize("@userAuthorizationService.isAccess('parade-state','EDIT')")
    @GetMapping("/edit")
    public String edit(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam(defaultValue = "false") boolean fill, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        LocalDate source = day;
        if (paradeStateService.report(day).isEmpty()) {
            Optional<LocalDate> previous = paradeStateService.previousDate(day);
            source = previous.orElse(null);
            model.addAttribute("copiedFrom", source);
        }
        Map<String, String> values = new HashMap<>();
        paradeStateService.values(source).forEach((k, v) -> values.put(k, String.valueOf(v)));
        if (!day.equals(source) || fill) fill(day, values, model);
        layout(model, day, paradeStateService.customRows(source));
        model.addAttribute("values", values);
        model.addAttribute("approvedLeave", leaveService.onLeave(day).size());
        scope(model);
        return "parade-state/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('parade-state','EDIT')")
    @PostMapping("/edit")
    public String save(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam Map<String, String> form, Model model, RedirectAttributes redirect) {
        CoyAccess.Scope scope = coyAccess.paradeState();
        if (!scope.all()) {
            String unit = DutyAllotService.paradeUnit(scope.coy());
            if (unit == null || date == null) {
                redirect.addFlashAttribute("flash", "You cannot change the parade state: your account has no coy.");
                return "redirect:/parade-state" + (date == null ? "" : "?date=" + date);
            }
            form = ownUnitOnly(date, form, unit);
        }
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
            scope(model);
            return "parade-state/form";
        }
        redirect.addFlashAttribute("flash", "Parade state saved.");
        return "redirect:/parade-state?date=" + date;
    }

    /** psAll: every column can be changed; psUnit: the CSM's own unit (column prefix), the rest is read only. */
    private void scope(Model model) {
        CoyAccess.Scope scope = coyAccess.paradeState();
        model.addAttribute("psAll", scope.all());
        model.addAttribute("psUnit", scope.all() ? null : DutyAllotService.paradeUnit(scope.coy()));
    }

    /**
     * A CSM's form: their unit's numbers from the form, everything else (other units, added rows) as the update page
     * showed it: the day's saved state, or for a day not reported yet the last state with the day's duty and leave.
     */
    private Map<String, String> ownUnitOnly(LocalDate day, Map<String, String> form, String unit) {
        Map<String, String> base = new HashMap<>();
        Map<String, String> custom;
        if (paradeStateService.report(day).isPresent()) {
            paradeStateService.values(day).forEach((k, v) -> base.put(k, String.valueOf(v)));
            custom = paradeStateService.customRows(day);
        } else {
            LocalDate source = paradeStateService.previousDate(day).orElse(null);
            paradeStateService.values(source).forEach((k, v) -> base.put(k, String.valueOf(v)));
            paradeSyncService.apply(day, base);
            custom = paradeStateService.customRows(source);
        }
        Map<String, String> unitOf = new HashMap<>();
        ParadeLayout.COLUMNS.forEach(c -> unitOf.put(c.key(), c.unit()));
        Map<String, String> out = new LinkedHashMap<>();
        form.forEach((k, v) -> {
            if (!k.startsWith("v.") && !k.startsWith("x.")) out.put(k, v);
        });
        custom.forEach((k, label) -> out.put("x." + k, label));
        base.forEach((k, v) -> {
            String[] rc = k.split("\\|", 2);
            if (rc.length == 2 && !unit.equals(unitOf.get(rc[1]))) out.put("v." + rc[0] + "." + rc[1], v);
        });
        form.forEach((k, v) -> {
            if (!k.startsWith("v.")) return;
            String[] parts = k.split("\\.", 3);
            if (parts.length == 3 && unit.equals(unitOf.get(parts[2]))
                    && (ParadeLayout.isInputRow(parts[1]) || custom.containsKey(parts[1]))) out.put(k, v);
        });
        return out;
    }

    /** Puts the day's duty allotment, approved leave and the rest of the held strength into the form's values ("row|col"). */
    private void fill(LocalDate day, Map<String, String> values, Model model) {
        ParadeFill f = paradeSyncService.apply(day, values);
        model.addAttribute("fill", f);
        model.addAttribute("fillDuty", f.allotted() > 0);
    }

    private void layout(Model model, LocalDate day, Map<String, String> customRows) {
        model.addAttribute("day", day);
        model.addAttribute("groups", ParadeLayout.GROUPS);
        model.addAttribute("columns", ParadeLayout.COLUMNS);
        model.addAttribute("totals", ParadeLayout.TOTALS);
        model.addAttribute("rows", ParadeLayout.rows(customRows));
        // who is in each duty / leave cell, shown when a cell is clicked (parade-state/names.html)
        model.addAttribute("names", dutyAllotService.paradeNames(day));
        Map<String, String> colRanks = new LinkedHashMap<>();
        ParadeLayout.COLUMNS.forEach(c -> colRanks.put(c.key(), c.rank()));
        model.addAttribute("colRanks", colRanks);
    }
}
