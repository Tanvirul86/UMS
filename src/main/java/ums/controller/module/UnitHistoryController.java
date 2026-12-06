package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.UnitHistory;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.UnitHistoryService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

/** Unit History (menu url "unit-history", top bar): VIEW = read, EDIT = change the text. */
@Controller
@RequestMapping("unit-history")
public class UnitHistoryController {

    @Autowired
    private UnitHistoryService unitHistoryService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('unit-history','VIEW')")
    @GetMapping
    public String index(Model model) {
        UnitHistory history = unitHistoryService.get().orElse(null);
        model.addAttribute("history", history);
        model.addAttribute("historyHtml", history == null ? null : UnitHistoryService.toHtml(history.getRawText()));
        model.addAttribute("canEdit", authz.isAccess("unit-history", "EDIT"));
        return "unit-history/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit-history','EDIT')")
    @GetMapping("/edit")
    public String edit(Model model) {
        model.addAttribute("text", unitHistoryService.get().map(UnitHistory::getRawText).orElse(""));
        return "unit-history/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('unit-history','EDIT')")
    @PostMapping("/edit")
    public String save(@RequestParam(required = false) String text, Model model, RedirectAttributes redirect) {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = rank == null ? user.getFullName() : rank + " " + user.getFullName();
        String error = unitHistoryService.save(text, user.getId(), name);
        if (error != null) {
            model.addAttribute("text", text);
            model.addAttribute("error", error);
            return "unit-history/form";
        }
        redirect.addFlashAttribute("flash", "Unit history saved.");
        return "redirect:/unit-history";
    }
}
