package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;
import ums.model.DailyOrder;
import ums.repo.DailyOrderRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** The CO's Daily Orders Part-1: one pasted text per date, shown on the dashboard and the Daily Orders page. */
@Service
public class DailyOrderService {

    public static final int MAX_LENGTH = 30000;

    @Autowired
    private DailyOrderRepository repository;

    @Transactional(readOnly = true)
    public Optional<DailyOrder> forDate(LocalDate date) {
        return repository.findByOrderDate(date);
    }

    @Transactional(readOnly = true)
    public List<DailyOrder> recent() {
        return repository.findTop30ByOrderByOrderDateDesc();
    }

    /** Saves the order for the date; an empty text removes that date's order. Returns an error or null. */
    @Transactional
    public String save(LocalDate date, String text, Long userId, String userName) {
        if (date == null) return "Select a date.";
        String body = text == null ? "" : text.replace("\r\n", "\n").strip();
        if (body.length() > MAX_LENGTH) return "The order is too long (at most " + MAX_LENGTH + " characters).";

        DailyOrder order = repository.findByOrderDate(date).orElse(null);
        if (body.isEmpty()) {
            if (order != null) repository.delete(order);
            return null;
        }
        if (order == null) {
            order = new DailyOrder();
            order.setOrderDate(date);
        }
        order.setRawText(body);
        order.setUpdatedBy(userId);
        order.setUpdatedByName(userName);
        order.setUpdatedAt(LocalDateTime.now());
        repository.save(order);
        return null;
    }

    /**
     * The pasted text as safe HTML: everything is escaped first, then WhatsApp *bold* and _italic_ become
     * &lt;strong&gt; / &lt;em&gt;. Line breaks are kept by the page's CSS (white-space: pre-wrap).
     */
    public static String toHtml(String text) {
        if (text == null) return "";
        String html = HtmlUtils.htmlEscape(text);
        html = html.replaceAll("(?<![\\w*])\\*([^*\\n]+?)\\*(?![\\w*])", "<strong>$1</strong>");
        html = html.replaceAll("(?<![\\w_])_([^_\\n]+?)_(?![\\w_])", "<em>$1</em>");
        return html;
    }
}
