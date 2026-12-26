package ums.module.manpower;

import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.auth.service.UserAuthorizationService;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.multipart.MultipartFile;

/**
 * Manpower State (top-bar menu url "manpower"): every member coy-wise with counts per rank, filtered on the page
 * (coy, Officer / JCO / Sgt / Cpl / Snk ..., trade, special skill, search). VIEW = see it, EDIT = set a member's coy and
 * trade, and import coy, trade, skill and APR from the master sheet (MasterSheetService).
 */
@Controller
@RequestMapping("manpower")
public class ManpowerController {

    @Autowired
    private CoyAccess coyAccess;
    @Autowired
    private FitnessTestService fitnessTests;
    @Autowired
    private ManpowerService service;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private MasterSheetService masterSheet;
    @Autowired
    private AuthUserRepository authUsers;
    @Autowired
    private ums.module.manpower.MemberBioService bioService;
    @Autowired
    private MasterSheetSyncService sheet;

    @PreAuthorize("@userAuthorizationService.isAccess('manpower','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) Long moved, Model model) {
        model.addAttribute("state", service.state());
        model.addAttribute("moved", moved);
        model.addAttribute("coys", ManpowerService.COYS);
        model.addAttribute("trades", ManpowerService.TRADES);
        model.addAttribute("skills", ManpowerService.SKILLS);
        model.addAttribute("columns", ManpowerService.COLUMNS);
        model.addAttribute("canEdit", authz.isAccess("manpower", "EDIT"));
        model.addAttribute("mpScope", coyAccess.manpower());
        boolean canManage = service.canCurrentUserManage();
        model.addAttribute("canManage", canManage);
        model.addAttribute("canBio", bioService.canCurrentUserViewAll());
        if (canManage) {
            model.addAttribute("removed", service.removed());
            model.addAttribute("rankChoices", service.rankChoices());
        }
        model.addAttribute("hasSheetUrl", masterSheet.hasSheetUrl());
        model.addAttribute("sheetOn", sheet.isEnabled());
        model.addAttribute("sheetSync", sheet.last());
        return "manpower/index";
    }

    /** Coy, trade, skill and APR from the master sheet: from its link (file = null) or an uploaded CSV. */
    @PreAuthorize("@userAuthorizationService.isAccess('manpower','EDIT')")
    @PostMapping("/import")
    public String importSheet(@RequestParam(required = false) MultipartFile file, RedirectAttributes redirect) {
        try {
            MasterSheetService.Report r = file != null && !file.isEmpty()
                    ? masterSheet.importCsv(file.getInputStream()) : masterSheet.importFromSheet();
            redirect.addFlashAttribute("flash", "Master sheet imported: " + r.getSummary());
            redirect.addFlashAttribute("flashOk", true);
        } catch (java.io.IOException e) {
            redirect.addFlashAttribute("flash", e.getMessage());
            redirect.addFlashAttribute("flashOk", false);
        }
        return "redirect:/manpower";
    }

    /** Coy, trade and skill of a member: every coy with Manpower EDIT, a CSM their own coy's members (CoyAccess). */
    @PreAuthorize("@userAuthorizationService.isAccess('manpower','VIEW')")
    @PostMapping("/{userId}")
    public String update(@PathVariable Long userId, @RequestParam(required = false) String coy,
                         @RequestParam(required = false) String trade, @RequestParam(required = false) String skill,
                         RedirectAttributes redirect) {
        CoyAccess.Scope scope = coyAccess.manpower();
        String error;
        if (!scope.any() || !scope.allows(coyAccess.coyOf(userId))) {
            error = scope.any() ? "You can change only the members of " + scope.label() + "." : "You cannot change the manpower.";
        } else {
            // a CSM keeps the member in their coy
            error = service.update(userId, scope.all() ? coy : scope.coy(), trade, skill);
        }
        redirect.addFlashAttribute("flash", error == null ? service.describe(userId) : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/manpower?moved=" + userId + "#edit";
    }

    /** A member's biodata from the master sheet (officer level, SuperAdmin / Admin / Adjt, Manpower EDIT, or the member). */
    @PreAuthorize("@userAuthorizationService.isAccess('manpower','VIEW')")
    @GetMapping("/member/{userId}")
    public String member(@PathVariable Long userId, Model model) {
        ums.module.manpower.MemberBioService.Bio bio = bioService.bio(userId)
                .orElseThrow(() -> new AccessDeniedException("No biodata for this member, or not allowed."));
        model.addAttribute("b", bio);
        model.addAttribute("s", bio.sheet());
        model.addAttribute("tests", fitnessTests.history(userId));
        return "manpower/member";
    }

    /** Adds a member (SuperAdmin, Admin, Adjt only). */
    @PreAuthorize("@userAuthorizationService.isAccess('manpower','VIEW')")
    @PostMapping("/add")
    public String add(@RequestParam(required = false) String armyNo, @RequestParam(required = false) Long rankId,
                      @RequestParam(required = false) String name, @RequestParam(required = false) String coy,
                      @RequestParam(required = false) String trade, @RequestParam(required = false) String mobile,
                      RedirectAttributes redirect) {
        requireManage();
        String error = service.add(currentUserId(), armyNo, rankId, name, coy, trade, mobile);
        redirect.addFlashAttribute("flash", error == null
                ? "Added " + armyNo.trim().toUpperCase() + ". First password: " + ManpowerService.FIRST_PASSWORD + "." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/manpower";
    }

    /** Removes a member from the manpower: the login is disabled, not deleted (SuperAdmin, Admin, Adjt only). */
    @PreAuthorize("@userAuthorizationService.isAccess('manpower','VIEW')")
    @PostMapping("/{userId}/remove")
    public String remove(@PathVariable Long userId, RedirectAttributes redirect) {
        requireManage();
        String error = service.remove(userId, currentUserId());
        redirect.addFlashAttribute("flash", error == null ? "Removed from the manpower. Restore it under Removed members." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/manpower";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('manpower','VIEW')")
    @PostMapping("/{userId}/restore")
    public String restore(@PathVariable Long userId, RedirectAttributes redirect) {
        requireManage();
        String error = service.restore(userId);
        redirect.addFlashAttribute("flash", error == null ? "Restored to the manpower." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/manpower?moved=" + userId;
    }

    private void requireManage() {
        if (!service.canCurrentUserManage()) throw new AccessDeniedException("Only SuperAdmin, Admin and Adjt add or remove members.");
    }

    private Long currentUserId() {
        AuthUser u = authUsers.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        return u == null ? null : u.getId();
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
