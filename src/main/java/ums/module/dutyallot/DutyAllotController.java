package ums.module.dutyallot;

import ums.module.manpower.CoyAccess;

import ums.module.paradestate.ParadeLayout;
import ums.auth.model.AuthUser;
import ums.auth.service.AuthUserService;
import ums.auth.service.UserAuthorizationService;
import ums.dashboard.DashboardService;
import ums.module.manpower.ManpowerService;
import ums.module.paradestate.ParadeSyncService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import ums.module.dutyallot.DutyAllotService.AllotResult;
import ums.module.dutyallot.DutyAllotService.DutyPage;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Duty Allotment (menu url "duty-allot"). The first page lists every duty of the day with what it needs and who is
 * on it; a duty's page has its requirement (ranks, coy, trade, points), who is on it and every member who can do it,
 * fairest first, to add by hand. VIEW = see it, EDIT = allot and set requirements. The allotment also runs by
 * itself (DutyAllotScheduler) and fills the parade state.
 */
@Controller
@RequestMapping("duty-allot")
public class DutyAllotController {

    @Autowired
    private CoyAccess coyAccess;
    @Autowired
    private DutyHolderRepository holders;
    @Autowired
    private DutyAssignmentRepository assignments;
    @Autowired
    private DutyAllotService service;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;
    @Autowired
    private ParadeSyncService paradeSync;
    @Autowired
    private DutyTypeService dutyTypes;

    private static final Logger LOG = LoggerFactory.getLogger(DutyAllotController.class);

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        model.addAttribute("day", service.day(day));
        model.addAttribute("recent", service.recentDates());
        model.addAttribute("hasRequirements", service.hasRequirements());
        model.addAttribute("window", DutyAllotService.WINDOW);
        model.addAttribute("canEdit", coyAccess.dutyAllot().all());
        model.addAttribute("dutyScope", coyAccess.dutyAllot());
        model.addAttribute("canParade", authz.isAccess("parade-state", "EDIT"));
        return "duty-allot/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','VIEW')")
    @GetMapping("/duty/{key}")
    public String duty(@PathVariable String key,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        DutyPage page = service.dutyPage(day, key).orElse(null);
        if (page == null) return "redirect:/duty-allot?date=" + day;
        model.addAttribute("page", page);
        model.addAttribute("ranks", ManpowerService.COLUMNS);
        model.addAttribute("coys", ManpowerService.COYS);
        model.addAttribute("maxPoints", DutyAllotService.MAX_POINTS);
        model.addAttribute("window", DutyAllotService.WINDOW);
        model.addAttribute("canEdit", coyAccess.dutyAllot().all());
        model.addAttribute("dutyScope", coyAccess.dutyAllot());
        model.addAttribute("added", ParadeLayout.isAddedDuty(key));
        return "duty-allot/duty";
    }

    /** Adds a duty beside the parade state's own duty rows; it opens so its requirement can be set. */
    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/types")
    public String addDuty(@RequestParam(required = false) String label,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, RedirectAttributes redirect) {
        if (!coyAccess.dutyAllot().all()) return flash(redirect, date, null, ALL_ONLY, false);
        DutyTypeService.Added r = dutyTypes.add(label, currentName());
        if (r.error() != null) return flash(redirect, date, null, r.error(), false);
        return flash(redirect, date, r.key(), "Duty added. Set its requirement below: which ranks and how many a day.", true);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/duty/{key}/rename")
    public String renameDuty(@PathVariable String key, @RequestParam(required = false) String label,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, RedirectAttributes redirect) {
        if (!coyAccess.dutyAllot().all()) return flash(redirect, date, key, ALL_ONLY, false);
        String error = dutyTypes.rename(key, label);
        return flash(redirect, date, key, error == null ? "Renamed." : error, error == null);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/duty/{key}/delete")
    public String deleteDuty(@PathVariable String key,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, RedirectAttributes redirect) {
        if (!coyAccess.dutyAllot().all()) return flash(redirect, date, key, ALL_ONLY, false);
        String label = DutyAllotService.dutyLabel(key);
        String error = dutyTypes.delete(key);
        return error == null ? flash(redirect, date, null, "Deleted \"" + label + "\".", true)
                : flash(redirect, date, key, error, false);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/duty/{key}/requirement")
    public String saveRequirement(@PathVariable String key, @RequestParam Map<String, String> form,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, RedirectAttributes redirect) {
        if (!coyAccess.dutyAllot().all()) return flash(redirect, date, key, ALL_ONLY, false);
        String error = service.saveRequirement(key, form);
        return flash(redirect, date, key, error == null ? "Requirement saved." : error, error == null);
    }

    /** Auto allot the day (duty = only that duty). */
    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/auto")
    public String auto(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam(defaultValue = "false") boolean redo, @RequestParam(required = false) String duty,
                       RedirectAttributes redirect) {
        if (!coyAccess.dutyAllot().all()) return flash(redirect, date, duty, ALL_ONLY, false);
        String back = duty == null || duty.isBlank() ? null : duty;
        if (!service.hasRequirements()) {
            return flash(redirect, date, back, "Open a duty and set its requirement first (which ranks, how many).", false);
        }
        AllotResult r = service.autoAllot(date, redo, currentName(), back);
        syncParade(date);
        StringBuilder msg = new StringBuilder(r.added() + " allotted");
        if (r.removed() > 0) msg.append(", ").append(r.removed()).append(redo ? " cleared" : " taken off (on leave / exempt)");
        msg.append('.');
        if (!r.shortages().isEmpty()) msg.append(" Not enough members: ").append(String.join("; ", r.shortages())).append('.');
        return flash(redirect, date, back, msg.toString(), r.shortages().isEmpty());
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/assign")
    public String assign(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                         @RequestParam String duty, @RequestParam(required = false) Long userId, RedirectAttributes redirect) {
        if (!mayChange(userId)) return flash(redirect, date, duty, notYourCoy(), false);
        String error = service.assign(date, duty, userId, currentName());
        syncParade(date);
        return flash(redirect, date, duty, error == null ? service.member(userId).map(m -> m.rank() + " " + m.name() + " added.").orElse("Added.") : error,
                error == null);
    }

    /** Makes the member a holder of the fixed duty (kept until released). */
    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/fix")
    public String fix(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                      @RequestParam String duty, @RequestParam Long userId, RedirectAttributes redirect) {
        if (!mayChange(userId)) return flash(redirect, date, duty, notYourCoy(), false);
        String error = service.fix(date, duty, userId, currentName());
        syncParade(date, LocalDate.now(), LocalDate.now().plusDays(1));
        String who = service.member(userId).map(m -> m.rank() + " " + m.name()).orElse("The member");
        return flash(redirect, date, duty, error == null ? who + " keeps this duty from now on, until released." : error, error == null);
    }

    /** Releases a holder of a fixed duty; the place is filled by a new holder or the next allotment. */
    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/holder/{id}/release")
    public String release(@PathVariable Long id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                          RedirectAttributes redirect) {
        if (!mayChange(holders.findById(id).map(DutyHolder::getUserId).orElse(null))) return flash(redirect, date, null, notYourCoy(), false);
        String duty = service.release(id, date);
        syncParade(date, LocalDate.now(), LocalDate.now().plusDays(1));
        return flash(redirect, date, duty, duty == null ? "That member no longer keeps the duty."
                : "Released. Choose who keeps it now with 📌 Keep below, or Auto fill to pick the fairest.", duty != null);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/{id}/replace")
    public String replace(@PathVariable Long id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                          @RequestParam(required = false) String back, RedirectAttributes redirect) {
        if (!mayChange(assignments.findById(id).map(DutyAssignment::getUserId).orElse(null))) return flash(redirect, date, back, notYourCoy(), false);
        String error = service.replace(id, null, currentName());
        syncParade(date);
        return flash(redirect, date, back, error == null ? "Given to the next member." : error, error == null);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/{id}/remove")
    public String remove(@PathVariable Long id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                         @RequestParam(required = false) String back, RedirectAttributes redirect) {
        if (!mayChange(assignments.findById(id).map(DutyAssignment::getUserId).orElse(null))) return flash(redirect, date, back, notYourCoy(), false);
        service.remove(id, currentName());
        syncParade(date);
        return flash(redirect, date, back, "Removed from the duty; not allotted again that day.", true);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/clear")
    public String clear(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, RedirectAttributes redirect) {
        if (!coyAccess.dutyAllot().all()) return flash(redirect, date, null, ALL_ONLY, false);
        service.clear(date);
        syncParade(date);
        return flash(redirect, date, null, "The day's allotment was cleared.", true);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/exempt/{userId}")
    public String exempt(@PathVariable Long userId, @RequestParam boolean exempt,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                         @RequestParam(required = false) String back, RedirectAttributes redirect) {
        if (!mayChange(userId)) return flash(redirect, date, back, notYourCoy(), false);
        service.setExempt(userId, exempt);
        String who = service.member(userId).map(m -> m.rank() + " " + m.name()).orElse("The member");
        return flash(redirect, date, back, who + (exempt ? " is left out of the automatic allotment." : " is in the automatic allotment again."), true);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','VIEW')")
    @GetMapping("/member/{userId}")
    public String member(@PathVariable Long userId,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                         @RequestParam(required = false) String back, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        List<DutyAssignment> history = service.history(userId, day);
        Map<String, String> labels = new HashMap<>();
        DutyAllotService.duties().forEach(d -> labels.put(d.key(), d.label()));
        model.addAttribute("member", service.member(userId).orElse(null));
        model.addAttribute("history", history);
        model.addAttribute("points", history.stream().mapToInt(DutyAssignment::getPoints).sum());
        model.addAttribute("labels", labels);
        model.addAttribute("date", day);
        model.addAttribute("back", back);
        model.addAttribute("window", DutyAllotService.WINDOW);
        return "duty-allot/member";
    }

    /** Every member's duties in the 30 days up to a date (default today). */
    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','VIEW')")
    @GetMapping("/summary")
    public String summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                          @RequestParam(required = false) Long open, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        Map<Long, List<DutyAllotService.SummaryDay>> days = new HashMap<>();
        List<DutyAllotService.SummaryRow> rows = service.summary(day, days);
        model.addAttribute("rows", rows);
        model.addAttribute("days", days);
        model.addAttribute("date", day);
        model.addAttribute("from", day.minusDays(DutyAllotService.WINDOW - 1L));
        model.addAttribute("window", DutyAllotService.WINDOW);
        model.addAttribute("coys", ManpowerService.COYS);
        model.addAttribute("ranks", ManpowerService.COLUMNS);
        model.addAttribute("totalDuties", rows.stream().mapToInt(r -> r.stat().count()).sum());
        model.addAttribute("noDuty", rows.stream().filter(r -> r.stat().count() == 0).count());
        model.addAttribute("duties", DutyAllotService.duties());
        model.addAttribute("canEdit", coyAccess.dutyAllot().any());
        model.addAttribute("dutyScope", coyAccess.dutyAllot());
        model.addAttribute("open", open);
        return "duty-allot/summary";
    }

    /** A member's duty on one day, changed from the summary page's day-wise list (duty empty = no duty). */
    @PreAuthorize("@userAuthorizationService.isAccess('duty-allot','EDIT')")
    @PostMapping("/member/{userId}/day")
    public String setDay(@PathVariable Long userId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
                         @RequestParam(required = false) String duty,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate upTo, RedirectAttributes redirect) {
        if (!mayChange(userId)) {
            redirect.addFlashAttribute("flash", notYourCoy());
            redirect.addFlashAttribute("flashOk", false);
            return "redirect:" + UriComponentsBuilder.fromPath("/duty-allot/summary")
                    .queryParam("date", upTo).queryParam("open", userId).toUriString();
        }
        String error = service.setDay(userId, day, duty, currentName());
        syncParade(day);
        redirect.addFlashAttribute("flash", error == null ? "Saved." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:" + UriComponentsBuilder.fromPath("/duty-allot/summary")
                .queryParam("date", upTo).queryParam("open", userId).toUriString();
    }

    /** Back to the duty's page (back = its key) or to the day's list. */
    private static String flash(RedirectAttributes redirect, LocalDate date, String back, String msg, boolean ok) {
        redirect.addFlashAttribute("flash", msg);
        redirect.addFlashAttribute("flashOk", ok);
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(back == null || back.isBlank() ? "/duty-allot" : "/duty-allot/duty/{key}")
                .queryParam("date", date);
        return "redirect:" + (back == null || back.isBlank() ? url.toUriString() : url.buildAndExpand(back).toUriString());
    }

    /**
     * Updates the parade state of the dates from their duty allotment (ParadeSyncService). Never fails the duty
     * change: the parade state can still be filled from its update page.
     */
    private void syncParade(LocalDate... dates) {
        String by = currentName() + " (duty allotment)";
        for (LocalDate d : new TreeSet<>(List.of(dates))) {
            try {
                paradeSync.sync(d, by);
            } catch (RuntimeException ex) {
                LOG.warn("Parade state {} not updated from the duty allotment: {}", d, ex.getMessage(), ex);
            }
        }
    }

    private static final String ALL_ONLY = "Only the BSM, Adjt and Admin change the duties and allot the whole day.";

    /** Whether the signed-in user may change this member's duties: every coy, or a CSM their own coy (CoyAccess). */
    private boolean mayChange(Long userId) {
        CoyAccess.Scope scope = coyAccess.dutyAllot();
        if (scope.all()) return true;
        return userId != null && scope.allows(service.member(userId).map(ManpowerService.Member::coy).orElse(null));
    }

    private String notYourCoy() {
        CoyAccess.Scope scope = coyAccess.dutyAllot();
        return scope.any() ? "You can change only the duties of " + scope.label() + "." : "You cannot change the duties.";
    }

    private String currentName() {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        return rank == null ? user.getFullName() : rank + " " + user.getFullName();
    }
}
