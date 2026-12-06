package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.SigEqptItem;
import ums.model.SigEqptState;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.SigEqptService;
import ums.service.UnitDocumentService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.util.List;

/**
 * Sig Eqpt (top-bar menu url "sig-eqpt"): the state of signal equipment as editable tables instead of a PDF.
 * VIEW = see the state and its saved copies (?state=id), EDIT = change it. The PDF uploaded earlier stays at
 * /sig-eqpt/pdf (UnitDocumentController).
 */
@Controller
@RequestMapping("sig-eqpt")
public class SigEqptController {

    @Autowired
    private SigEqptService service;
    @Autowired
    private UnitDocumentService documentService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('sig-eqpt','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) Long state, Model model) {
        SigEqptState shown = state == null ? null : service.state(state).orElse(null);
        model.addAttribute("sections", service.view(shown == null ? null : shown.getId()));
        model.addAttribute("shown", shown);
        model.addAttribute("last", service.lastSaved().orElse(null));
        model.addAttribute("history", service.history());
        model.addAttribute("hasPdf", documentService.get("sig-eqpt").isPresent());
        model.addAttribute("canEdit", authz.isAccess("sig-eqpt", "EDIT"));
        return "sig-eqpt/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('sig-eqpt','EDIT')")
    @GetMapping("/edit")
    public String edit(Model model) {
        form(model, service.live());
        return "sig-eqpt/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('sig-eqpt','EDIT')")
    @PostMapping("/edit")
    public String save(@RequestParam MultiValueMap<String, String> form, Model model, RedirectAttributes redirect) {
        String error = service.save(form, actorName());
        if (error != null) {
            form(model, service.fromForm(form));
            model.addAttribute("error", error);
            return "sig-eqpt/form";
        }
        redirect.addFlashAttribute("flash", "State of Sig Eqpt saved.");
        return "redirect:/sig-eqpt";
    }

    private void form(Model model, List<SigEqptItem> items) {
        model.addAttribute("sectionList", SigEqptService.SECTIONS);
        model.addAttribute("items", items);
    }

    private String actorName() {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        return rank == null ? user.getFullName() : rank + " " + user.getFullName();
    }
}
