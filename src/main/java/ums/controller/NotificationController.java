package ums.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import ums.service.NotificationService;

import java.util.Map;

/** The bell: open a notification (marks it read), mark all read, and the unread count for the badge. Own notifications only. */
@Controller
@RequestMapping("notifications")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @GetMapping("/{id}/open")
    public String open(@PathVariable Long id) {
        return "redirect:" + notificationService.open(id);
    }

    @PostMapping("/read-all")
    public String readAll() {
        notificationService.markAllRead();
        return "redirect:/main";
    }

    @GetMapping("/unread-count")
    @ResponseBody
    public Map<String, Long> unreadCount() {
        return Map.of("unread", notificationService.unreadCount());
    }
}
