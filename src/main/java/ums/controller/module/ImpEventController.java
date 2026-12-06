package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.ImpEvent;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.ImpEventService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Upcoming Imp Events (menu url "imp-events", hidden from the menus; reached from the dashboard card):
 * VIEW = see the list, EDIT = add / change / delete events.
 */
@Controller
@RequestMapping("imp-events")
public class ImpEventController {

    @Autowired
    private ImpEventService impEventService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('imp-events','VIEW')")
    @GetMapping
    public String index(Model model) {
        LocalDate today = LocalDate.now();
        model.addAttribute("today", today);
        List<ImpEvent> upcoming = impEventService.upcoming(today);
        Map<Long, String> when = new HashMap<>();
        upcoming.forEach(e -> when.put(e.getId(), ImpEventService.whenLabel(e.getEventDate(), today)));
        model.addAttribute("upcoming", upcoming);
        model.addAttribute("when", when);
        model.addAttribute("past", impEventService.past(today));
        model.addAttribute("canEdit", authz.isAccess("imp-events", "EDIT"));
        return "imp-events/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('imp-events','EDIT')")
    @GetMapping({"/new", "/{id}/edit"})
    public String form(@PathVariable(required = false) Long id, Model model, RedirectAttributes redirect) {
        ImpEvent event = id == null ? new ImpEvent() : impEventService.get(id).orElse(null);
        if (event == null) {
            redirect.addFlashAttribute("flash", "The event no longer exists.");
            return "redirect:/imp-events";
        }
        model.addAttribute("event", event);
        return "imp-events/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('imp-events','EDIT')")
    @PostMapping("/save")
    public String save(@RequestParam(required = false) Long id, @RequestParam(required = false) String title,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate eventDate,
                       @RequestParam(required = false) String eventTime, @RequestParam(required = false) String venue,
                       Model model, RedirectAttributes redirect) {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = rank == null ? user.getFullName() : rank + " " + user.getFullName();
        String error = impEventService.save(id, title, eventDate, eventTime, venue, user.getId(), name);
        if (error != null) {
            ImpEvent event = new ImpEvent();
            event.setId(id);
            event.setTitle(title);
            event.setEventDate(eventDate);
            event.setEventTime(eventTime);
            event.setVenue(venue);
            model.addAttribute("event", event);
            model.addAttribute("error", error);
            return "imp-events/form";
        }
        redirect.addFlashAttribute("flash", id == null ? "Event added." : "Event saved.");
        return "redirect:/imp-events";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('imp-events','EDIT')")
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        impEventService.delete(id);
        redirect.addFlashAttribute("flash", "Event deleted.");
        return "redirect:/imp-events";
    }
}
