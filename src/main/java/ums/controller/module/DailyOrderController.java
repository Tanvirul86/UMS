package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.DailyOrder;
import ums.model.auth.AuthUser;
import ums.service.DailyOrderService;
import ums.service.DashboardService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;

/**
 * Daily Orders Part-1 (menu url "daily-orders"): VIEW = read a day's orders, EDIT = write them
 * in the paper's format (header, duty roster, numbered paragraphs, signature); every day is kept in the database.
 * Today's orders are also shown on the dashboard.
 */
@Controller
@RequestMapping("daily-orders")
public class DailyOrderController {

    @Autowired
    private DailyOrderService dailyOrderService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('daily-orders','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        DailyOrder order = dailyOrderService.forDate(day).orElse(null);
        model.addAttribute("day", day);
        model.addAttribute("order", order);
        model.addAttribute("orderHtml", order == null || order.isStructured() ? null : DailyOrderService.toHtml(order.getRawText()));
        model.addAttribute("categories", DailyOrderService.DUTY_CATEGORIES);
        model.addAttribute("recent", dailyOrderService.recent());
        model.addAttribute("canEdit", authz.isAccess("daily-orders", "EDIT"));
        return "daily-orders/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('daily-orders','EDIT')")
    @GetMapping("/edit")
    public String edit(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        form(model, day, dailyOrderService.draft(day));
        model.addAttribute("isNew", dailyOrderService.forDate(day).isEmpty());
        return "daily-orders/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('daily-orders','EDIT')")
    @PostMapping("/edit")
    public String save(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam MultiValueMap<String, String> form, Model model, RedirectAttributes redirect) {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = rank == null ? user.getFullName() : rank + " " + user.getFullName();
        DailyOrder order = dailyOrderService.fromForm(date, form);
        String error = dailyOrderService.save(order, user.getId(), name);
        if (error != null) {
            LocalDate day = date == null ? LocalDate.now() : date;
            form(model, day, dailyOrderService.fromForm(day, form));
            model.addAttribute("error", error);
            return "daily-orders/form";
        }
        boolean cleared = order.getParas().isEmpty() && order.getDuties().isEmpty();
        redirect.addFlashAttribute("flash", cleared ? "Daily orders removed for this date." : "Daily orders saved.");
        return "redirect:/daily-orders?date=" + date;
    }

    private void form(Model model, LocalDate day, DailyOrder order) {
        model.addAttribute("day", day);
        model.addAttribute("order", order);
        model.addAttribute("categories", DailyOrderService.DUTY_CATEGORIES);
    }
}
