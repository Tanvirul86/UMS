package ums.notification;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Notifications under the bell. Out-pass and leave tell the approvers about a new request and the member about
 * the decision. The bell (fragments/menu.html) reads the signed-in user's unread count and latest messages.
 */
@Service("notificationService")
public class NotificationService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM, HH:mm", Locale.ENGLISH);

    @Autowired
    private NotificationRepository repository;

    @Autowired
    private HttpSession session;

    /** What the bell shows for the signed-in user. */
    public record Bell(long unread, List<Item> items) { }

    public record Item(Long id, String title, String message, String when, boolean read) { }

    // ------------------------------------------------------------------ sending

    /** Tells everyone who may decide requests of the module (url "outpass" / "leave"), except the requester. */
    @Transactional(propagation = Propagation.REQUIRED)
    public void notifyApprovers(String moduleUrl, Long exceptUserId, String title, String message, String link) {
        List<Long> ids = new ArrayList<>(repository.findApproverIds(moduleUrl));
        ids.removeIf(id -> id.equals(exceptUserId));
        send(ids, title, message, link);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void notifyUser(Long userId, String title, String message, String link) {
        if (userId != null) send(List.of(userId), title, message, link);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void notifyUsers(Collection<Long> userIds, String title, String message, String link) {
        if (userIds != null && !userIds.isEmpty()) send(userIds, title, message, link);
    }

    private void send(Collection<Long> userIds, String title, String message, String link) {
        LocalDateTime now = LocalDateTime.now();
        for (Long id : userIds) {
            Notification n = new Notification();
            n.setUserId(id);
            n.setTitle(cut(title, 120));
            n.setMessage(cut(message, 300));
            n.setLink(cut(link, 200));
            n.setRead(false);
            n.setCreatedAt(now);
            repository.save(n);
        }
    }

    // ------------------------------------------------------------------ reading (signed-in user)

    /** For the bell on every page; empty when nobody is signed in or the table cannot be read. */
    @Transactional(readOnly = true)
    public Bell bell() {
        Long userId = currentUserId();
        if (userId == null) return new Bell(0, Collections.emptyList());
        try {
            LocalDate today = LocalDate.now();
            List<Item> items = repository.findTop15ByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                    .map(n -> new Item(n.getId(), n.getTitle(), n.getMessage(),
                            n.getCreatedAt().toLocalDate().equals(today) ? "Today, " + n.getCreatedAt().format(TIME) : n.getCreatedAt().format(DAY),
                            n.isRead()))
                    .toList();
            return new Bell(repository.countByUserIdAndReadFalse(userId), items);
        } catch (RuntimeException ex) {
            return new Bell(0, Collections.emptyList()); // a broken bell must not break every page
        }
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        Long userId = currentUserId();
        return userId == null ? 0 : repository.countByUserIdAndReadFalse(userId);
    }

    /** Marks the signed-in user's notification read and returns its link ("/main" when it is not theirs). */
    @Transactional
    public String open(Long id) {
        Long userId = currentUserId();
        Notification n = id == null ? null : repository.findById(id).orElse(null);
        if (n == null || userId == null || !n.getUserId().equals(userId)) return "/main";
        if (!n.isRead()) {
            n.setRead(true);
            repository.save(n);
        }
        String link = n.getLink();
        return link == null || !link.startsWith("/") || link.startsWith("//") ? "/main" : link;
    }

    @Transactional
    public void markAllRead() {
        Long userId = currentUserId();
        if (userId != null) repository.markAllRead(userId);
    }

    private Long currentUserId() {
        Object id = session.getAttribute("userId");
        return id == null ? null : Long.valueOf(id.toString());
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
