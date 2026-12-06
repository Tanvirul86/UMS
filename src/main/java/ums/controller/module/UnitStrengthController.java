package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.UnitStrengthService;
import ums.service.auth.AuthUserService;

import java.util.HashMap;
import java.util.Map;

/**
 * Edit the dashboard's Unit Strength numbers (menu url "unit-strength", hidden from the menus; reached from the
 * card's Edit link). EDIT only: ADMIN (SUPERADMIN always).
 */
@Controller
@RequestMapping("unit-strength")
public class UnitStrengthController {

    @Autowired
    private UnitStrengthService unitStrengthService;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('unit-strength','EDIT')")
    @GetMapping("/edit")
    public String edit(Model model) {
        model.addAttribute("units", UnitStrengthService.UNITS);
        model.addAttribute("categories", UnitStrengthService.CATEGORIES);
        model.addAttribute("values", storedValues());
        return "unit-strength/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit-strength','EDIT')")
    @PostMapping("/edit")
    public String save(@RequestParam Map<String, String> form, Model model, RedirectAttributes redirect) {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = rank == null ? user.getFullName() : rank + " " + user.getFullName();
        String error = unitStrengthService.save(form, user.getId(), name);
        if (error != null) {
            model.addAttribute("units", UnitStrengthService.UNITS);
            model.addAttribute("categories", UnitStrengthService.CATEGORIES);
            model.addAttribute("values", form);
            model.addAttribute("error", error);
            return "unit-strength/form";
        }
        redirect.addFlashAttribute("flash", "Unit strength saved.");
        return "redirect:/unit-strength/edit";
    }

    /** The stored numbers as form values ("bn.officers" -> "17"); a unit that is not set has no entries. */
    private Map<String, String> storedValues() {
        Map<String, String> values = new HashMap<>();
        unitStrengthService.all().forEach((key, s) -> {
            long[] counts = s.counts();
            for (int i = 0; i < counts.length; i++) {
                values.put(key + "." + UnitStrengthService.CATEGORIES[i], String.valueOf(counts[i]));
            }
        });
        return values;
    }
}
