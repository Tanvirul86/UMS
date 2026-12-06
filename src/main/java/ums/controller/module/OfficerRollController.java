package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.OfficerEntry;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.OfficerRollService;
import ums.service.UnitDocumentService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;

/**
 * Officers List (top-bar menu url "officers"): the officers' nominal roll as data. VIEW = see it, EDIT = add
 * (posted in), edit, move, post out, delete, and set the Auth. The PDF uploaded earlier stays at /officers/pdf.
 */
@Controller
@RequestMapping("officers")
public class OfficerRollController {

    @Autowired
    private OfficerRollService service;
    @Autowired
    private UnitDocumentService documentService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('officers','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) Long saved, Model model) {
        model.addAttribute("groups", service.roll());
        model.addAttribute("state", service.state());
        model.addAttribute("meta", service.meta());
        model.addAttribute("updated", service.lastUpdated());
        model.addAttribute("postedOut", service.postedOut());
        model.addAttribute("hasPdf", documentService.get("officers").isPresent());
        model.addAttribute("canEdit", authz.isAccess("officers", "EDIT"));
        model.addAttribute("saved", saved);
        return "officers/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('officers','EDIT')")
    @GetMapping({"/new", "/{id}/edit"})
    public String form(@PathVariable(required = false) Long id, Model model, RedirectAttributes redirect) {
        OfficerEntry o = id == null ? new OfficerEntry() : service.find(id).orElse(null);
        if (o == null) return flash(redirect, "Officer not found.", null, null);
        model.addAttribute("o", o);
        model.addAttribute("ranks", OfficerRollService.RANKS);
        model.addAttribute("sections", OfficerEntry.Section.values());
        model.addAttribute("titles", OfficerRollService.SECTION_TITLES);
        return "officers/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('officers','EDIT')")
    @PostMapping({"/new", "/{id}/edit"})
    public String save(@PathVariable(required = false) Long id, @RequestParam(required = false) OfficerEntry.Section section,
                       @RequestParam(required = false) String baNo, @RequestParam(required = false) String rankCode,
                       @RequestParam(required = false) String nameBn, @RequestParam(required = false) String nameEn,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joinedOn,
                       @RequestParam(required = false) String mobile, @RequestParam(required = false) String course,
                       @RequestParam(required = false) String appointment, @RequestParam(required = false) Integer position,
                       Model model, RedirectAttributes redirect) {
        String error = service.save(id, section, baNo, rankCode, nameBn, nameEn, joinedOn, mobile, course, appointment, position, actorName());
        if (error == null) return flash(redirect, null, id == null ? "Officer added." : "Officer saved.", null);
        OfficerEntry o = new OfficerEntry();
        o.setId(id);
        o.setSection(section == null ? OfficerEntry.Section.POSTED : section);
        o.setBaNo(baNo);
        o.setRankCode(rankCode);
        o.setNameBn(nameBn);
        o.setNameEn(nameEn);
        o.setJoinedOn(joinedOn);
        o.setMobile(mobile);
        o.setCourse(course);
        o.setAppointment(appointment);
        model.addAttribute("o", o);
        model.addAttribute("position", position);
        model.addAttribute("ranks", OfficerRollService.RANKS);
        model.addAttribute("sections", OfficerEntry.Section.values());
        model.addAttribute("titles", OfficerRollService.SECTION_TITLES);
        model.addAttribute("error", error);
        return "officers/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('officers','EDIT')")
    @PostMapping("/{id}/move")
    public String move(@PathVariable Long id, @RequestParam int by, RedirectAttributes redirect) {
        return flash(redirect, service.move(id, by), null, id);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('officers','EDIT')")
    @PostMapping("/{id}/out")
    public String postOut(@PathVariable Long id, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate on,
                          @RequestParam(required = false) String note, RedirectAttributes redirect) {
        return flash(redirect, service.postOut(id, on, note, actorName()), "Posted out. The officer is kept under \"Posted out\".", null);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('officers','EDIT')")
    @PostMapping("/{id}/restore")
    public String restore(@PathVariable Long id, RedirectAttributes redirect) {
        return flash(redirect, service.restore(id, actorName()), "Officer brought back to the list.", id);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('officers','EDIT')")
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        return flash(redirect, service.delete(id), "Officer deleted.", null);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('officers','EDIT')")
    @PostMapping("/meta")
    public String meta(@RequestParam(required = false) String attachedTitle, @RequestParam(required = false) Integer authLtCol,
                       @RequestParam(required = false) Integer authMaj, @RequestParam(required = false) Integer authCapt,
                       @RequestParam(required = false) Integer authLt, RedirectAttributes redirect) {
        return flash(redirect, service.saveMeta(attachedTitle, authLtCol, authMaj, authCapt, authLt, actorName()), "Saved.", null);
    }

    private String flash(RedirectAttributes redirect, String error, String success, Long id) {
        if (error != null || success != null) {
            redirect.addFlashAttribute("flash", error == null ? success : error);
            redirect.addFlashAttribute("flashOk", error == null);
        }
        return "redirect:/officers" + (id != null && error == null ? "?saved=" + id : "");
    }

    private String actorName() {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        return rank == null ? user.getFullName() : rank + " " + user.getFullName();
    }
}
