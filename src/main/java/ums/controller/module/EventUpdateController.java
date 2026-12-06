package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.EventUpdate;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.EventUpdateParser;
import ums.service.EventUpdateService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Event Update (menu url "event-update"): VIEW = read a day's events, EDIT = paste the day's message.
 * Today's events are also shown on the dashboard.
 */
@Controller
@RequestMapping("event-update")
public class EventUpdateController {

    @Autowired
    private EventUpdateService eventUpdateService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('event-update','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        EventUpdate update = eventUpdateService.forDate(day).orElse(null);
        List<EventUpdateParser.Event> events = update == null ? List.of() : EventUpdateParser.parse(update.getRawText());
        if (day.equals(LocalDate.now())) {
            EventUpdateParser.markProgress(events, LocalTime.now());
        }
        model.addAttribute("day", day);
        model.addAttribute("update", update);
        model.addAttribute("events", events);
        model.addAttribute("recent", eventUpdateService.recent());
        model.addAttribute("canEdit", authz.isAccess("event-update", "EDIT"));
        return "event-update/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('event-update','EDIT')")
    @GetMapping("/edit")
    public String edit(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        model.addAttribute("day", day);
        model.addAttribute("text", eventUpdateService.forDate(day).map(EventUpdate::getRawText).orElse(""));
        return "event-update/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('event-update','EDIT')")
    @PostMapping("/edit")
    public String save(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam(required = false) String text, Model model, RedirectAttributes redirect) {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = rank == null ? user.getFullName() : rank + " " + user.getFullName();
        String error = eventUpdateService.save(date, text, user.getId(), name);
        if (error != null) {
            model.addAttribute("day", date == null ? LocalDate.now() : date);
            model.addAttribute("text", text);
            model.addAttribute("error", error);
            return "event-update/form";
        }
        boolean cleared = text == null || text.isBlank();
        redirect.addFlashAttribute("flash", cleared ? "Event update removed for this date." : "Event update saved.");
        return "redirect:/event-update?date=" + date;
    }
}
