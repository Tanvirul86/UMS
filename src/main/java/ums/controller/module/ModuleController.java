package ums.controller.module;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Landing pages for the unit modules shown in the sidebar (Menu rows seeded by db/migration/seed-unit-modules.sql).
 * Each url is also the module's permission key on the Access screen. The pages are placeholders until each
 * module's screens are built.
 */
@Controller
public class ModuleController {

    @PreAuthorize("@userAuthorizationService.isAccess('parade-state','VIEW')")
    @GetMapping("/parade-state")
    public String paradeState(Model model) {
        return page(model, "Parade State", "প্যারেড স্টেট",
                "Daily strength return: present, on leave, out pass, sick and other states of all ranks.");
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','VIEW')")
    @GetMapping("/leave")
    public String leave(Model model) {
        return page(model, "Leave Management", "ছুটি ব্যবস্থাপনা",
                "Apply for, recommend and approve leave, and keep each member's leave balance.");
    }

    @PreAuthorize("@userAuthorizationService.isAccess('vehicle','VIEW')")
    @GetMapping("/vehicle")
    public String vehicle(Model model) {
        return page(model, "Vehicle Management", "যানবাহন ব্যবস্থাপনা",
                "Unit vehicles, drivers, trip requisitions and maintenance.");
    }

    @PreAuthorize("@userAuthorizationService.isAccess('task','VIEW')")
    @GetMapping("/task")
    public String task(Model model) {
        return page(model, "Task Management", "কাজ ব্যবস্থাপনা",
                "Assign tasks, set deadlines and follow their progress.");
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit-history','VIEW')")
    @GetMapping("/unit-history")
    public String unitHistory(Model model) {
        return page(model, "Unit History", "ইউনিট ইতিহাস",
                "The unit's raising, lineage, honours, past commanding officers and milestones.");
    }

    private String page(Model model, String title, String bnTitle, String summary) {
        model.addAttribute("moduleTitle", title);
        model.addAttribute("moduleBnTitle", bnTitle);
        model.addAttribute("moduleSummary", summary);
        return "module/placeholder";
    }
}
