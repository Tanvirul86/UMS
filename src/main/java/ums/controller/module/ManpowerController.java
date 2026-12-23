package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.service.ManpowerService;
import ums.service.MasterSheetSyncService;
import ums.service.auth.UserAuthorizationService;

/**
 * Manpower State (top-bar menu url "manpower"): every member coy-wise with counts per rank, filtered on the page
 * (coy, Officer / JCO / Sgt / Cpl / Snk ..., search). VIEW = see it, EDIT = set a member's coy and trade.
 */
@Controller
@RequestMapping("manpower")
public class ManpowerController {

    @Autowired
    private ManpowerService service;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private MasterSheetSyncService sheet;

    @PreAuthorize("@userAuthorizationService.isAccess('manpower','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) Long moved, Model model) {
        model.addAttribute("state", service.state());
        model.addAttribute("moved", moved);
        model.addAttribute("coys", ManpowerService.COYS);
        model.addAttribute("columns", ManpowerService.COLUMNS);
        model.addAttribute("canEdit", authz.isAccess("manpower", "EDIT"));
        model.addAttribute("sheetOn", sheet.isEnabled());
        model.addAttribute("sheetSync", sheet.last());
        return "manpower/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('manpower','EDIT')")
    @PostMapping("/{userId}")
    public String update(@PathVariable Long userId, @RequestParam(required = false) String coy,
                         @RequestParam(required = false) String trade, RedirectAttributes redirect) {
        String error = service.update(userId, coy, trade);
        redirect.addFlashAttribute("flash", error == null ? service.describe(userId) : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/manpower?moved=" + userId + "#edit";
    }

    /** Pulls the master Google Sheet now, instead of waiting for the next automatic sync. */
    @PreAuthorize("@userAuthorizationService.isAccess('manpower','EDIT')")
    @PostMapping("/sync")
    public String sync(RedirectAttributes redirect) {
        MasterSheetSyncService.Result r = sheet.sync();
        redirect.addFlashAttribute("flash", r.message());
        redirect.addFlashAttribute("flashOk", r.ok());
        return "redirect:/manpower";
    }
}
