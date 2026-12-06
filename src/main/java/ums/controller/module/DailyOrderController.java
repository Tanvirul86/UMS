package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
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
 * Daily Orders Part-1 (menu url "daily-orders"): VIEW = read a day's orders, EDIT = paste the CO's orders.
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
        model.addAttribute("orderHtml", order == null ? null : DailyOrderService.toHtml(order.getRawText()));
        model.addAttribute("recent", dailyOrderService.recent());
        model.addAttribute("canEdit", authz.isAccess("daily-orders", "EDIT"));
        return "daily-orders/index";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('daily-orders','EDIT')")
    @GetMapping("/edit")
    public String edit(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        model.addAttribute("day", day);
        model.addAttribute("text", dailyOrderService.forDate(day).map(DailyOrder::getRawText).orElse(""));
        return "daily-orders/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('daily-orders','EDIT')")
    @PostMapping("/edit")
    public String save(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam(required = false) String text, Model model, RedirectAttributes redirect) {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = rank == null ? user.getFullName() : rank + " " + user.getFullName();
        String error = dailyOrderService.save(date, text, user.getId(), name);
        if (error != null) {
            model.addAttribute("day", date == null ? LocalDate.now() : date);
            model.addAttribute("text", text);
            model.addAttribute("error", error);
            return "daily-orders/form";
        }
        boolean cleared = text == null || text.isBlank();
        redirect.addFlashAttribute("flash", cleared ? "Daily orders removed for this date." : "Daily orders saved.");
        return "redirect:/daily-orders?date=" + date;
    }
}
