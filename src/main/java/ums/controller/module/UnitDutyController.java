package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.UnitDuty;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.UnitDutyService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;

/**
 * Unit Duty (menu url "unit-duty", hidden from the menus; reached from the dashboard card):
 * VIEW = see a day's duty personnel, EDIT = set them. Today's duty is shown on the dashboard.
 */
@Controller
@RequestMapping("unit-duty")
public class UnitDutyController {

    @Autowired
    private UnitDutyService unitDutyService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('unit-duty','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        model.addAttribute("day", day);
        UnitDuty duty = unitDutyService.forDate(day).orElse(null);
        UnitDuty fromOrders = duty == null ? unitDutyService.draftFromOrders(day).orElse(null) : null;
        model.addAttribute("duty", duty != null ? duty : fromOrders);
        model.addAttribute("fromOrders", fromOrders != null);
        model.addAttribute("recent", unitDutyService.recent());
        model.addAttribute("canEdit", authz.isAccess("unit-duty", "EDIT"));
        return "unit-duty/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit-duty','EDIT')")
    @GetMapping("/edit")
    public String edit(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        model.addAttribute("day", day);
        // a date without a duty starts from the duty detailed for it in the daily orders
        model.addAttribute("duty", unitDutyService.forDate(day)
                .or(() -> unitDutyService.draftFromOrders(day)).orElseGet(UnitDuty::new));
        return "unit-duty/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit-duty','EDIT')")
    @PostMapping("/edit")
    public String save(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam(required = false) String officer, @RequestParam(required = false) String jco,
                       @RequestParam(required = false) String nco, @RequestParam(required = false) String clk,
                       @RequestParam(required = false) String runner, Model model, RedirectAttributes redirect) {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = rank == null ? user.getFullName() : rank + " " + user.getFullName();
        String error = unitDutyService.save(date, officer, jco, nco, clk, runner, user.getId(), name);
        if (error != null) {
            UnitDuty duty = new UnitDuty();
            duty.setOfficer(officer);
            duty.setJco(jco);
            duty.setNco(nco);
            duty.setClk(clk);
            duty.setRunner(runner);
            model.addAttribute("day", date == null ? LocalDate.now() : date);
            model.addAttribute("duty", duty);
            model.addAttribute("error", error);
            return "unit-duty/form";
        }
        redirect.addFlashAttribute("flash", "Unit duty saved.");
        return "redirect:/unit-duty?date=" + date;
    }
}
