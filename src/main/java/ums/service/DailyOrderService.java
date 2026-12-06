package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.HtmlUtils;
import ums.model.DailyOrder;
import ums.model.DailyOrderDuty;
import ums.model.DailyOrderPara;
import ums.repo.DailyOrderRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The CO's Daily Orders Part-1 (দৈনিক আদেশাবলী ১ম খন্ড), one per date: header, duty roster (পাহারা এবং কর্তব্য),
 * numbered paragraphs and signature. Shown on the Daily Orders page and (as plain text) on the dashboard.
 */
@Service
public class DailyOrderService {

    public static final int MAX_LENGTH = 30000;
    public static final int MAX_PARAS = 60;
    /** Rows per duty category on the form (the paper lists the next three days). */
    public static final int DUTY_ROWS = 3;
    public static final String DUTY_HEADING = "পাহারা এবং কর্তব্য";

    /** Duty roster categories: key and heading, in the order of the paper form. */
    public static final List<String[]> DUTY_CATEGORIES = List.of(
            new String[]{"officer", "কর্তব্যরত অফিসার"},
            new String[]{"jco", "কর্তব্যরত জেসিও"},
            new String[]{"nco", "কর্তব্যরত এনসিও"},
            new String[]{"clk", "কর্তব্যরত করণিক"},
            new String[]{"runner", "কর্তব্যরত সংবাদ বাহক"});

    private static final String[] BN_MONTHS = {"জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
            "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"};

    @Autowired
    private DailyOrderRepository repository;

    @Transactional(readOnly = true)
    public Optional<DailyOrder> forDate(LocalDate date) {
        Optional<DailyOrder> order = repository.findByOrderDate(date);
        order.ifPresent(DailyOrderService::load);
        return order;
    }

    @Transactional(readOnly = true)
    public List<DailyOrder> recent() {
        return repository.findTop30ByOrderByOrderDateDesc();
    }

    /**
     * The form for a date: the saved order, or a new one that carries on from the last earlier order
     * (header, place, signature, next issue no and serial, and duty names already detailed for the coming days).
     */
    @Transactional(readOnly = true)
    public DailyOrder draft(LocalDate day) {
        DailyOrder saved = repository.findByOrderDate(day).orElse(null);
        DailyOrder draft = new DailyOrder();
        draft.setOrderDate(day);
        if (saved != null) {
            copyInto(saved, draft);
            if (!saved.isStructured() && saved.getRawText() != null) {
                // an order pasted before the structured form: its text becomes the first paragraph
                draft.getParas().add(para(draft, 0, null, null, saved.getRawText()));
            }
        } else {
            DailyOrder prev = repository.findFirstByOrderDateLessThanOrderByOrderDateDesc(day).orElse(null);
            if (prev != null) {
                draft.setHeaderLine(prev.getHeaderLine());
                draft.setPlace(prev.getPlace());
                draft.setSignName(prev.getSignName());
                draft.setSignRank(prev.getSignRank());
                draft.setSignAppt(prev.getSignAppt());
                draft.setIssueNo(next(prev.getIssueNo(), 1));
                draft.setDutySerial(next(lastSerial(prev), 1));
                for (DailyOrderDuty d : prev.getDuties()) {
                    if (d.getDutyDate() != null && d.getDutyDate().isAfter(day) && d.isFilled()) {
                        draft.getDuties().add(duty(draft, d.getCategory(), 0, d.getDutyDate(), d.getRankLabel(), d.getName()));
                    }
                }
            }
            draft.getParas().add(para(draft, 0, next(draft.getDutySerial(), 1), null, null));
        }
        padDuties(draft, day);
        return draft;
    }

    /** Reads the order form (field names as in daily-orders/form.html) into an unsaved order. */
    public DailyOrder fromForm(LocalDate day, MultiValueMap<String, String> form) {
        DailyOrder o = new DailyOrder();
        o.setOrderDate(day);
        o.setIssueNo(clean(form.getFirst("issueNo")));
        o.setPlace(clean(form.getFirst("place")));
        o.setHeaderLine(clean(form.getFirst("headerLine")));
        o.setDutySerial(clean(form.getFirst("dutySerial")));
        o.setSignName(clean(form.getFirst("signName")));
        o.setSignRank(clean(form.getFirst("signRank")));
        o.setSignAppt(clean(form.getFirst("signAppt")));
        for (String[] cat : DUTY_CATEGORIES) {
            for (int i = 0; i < DUTY_ROWS; i++) {
                String p = "duty." + cat[0] + "." + i + ".";
                LocalDate date = parseDate(form.getFirst(p + "date"));
                o.getDuties().add(duty(o, cat[0], i, date, clean(form.getFirst(p + "rank")), clean(form.getFirst(p + "name"))));
            }
        }
        List<String> serials = list(form, "paraSerial");
        List<String> headings = list(form, "paraHeading");
        List<String> bodies = list(form, "paraBody");
        int n = Math.max(serials.size(), Math.max(headings.size(), bodies.size()));
        for (int i = 0; i < n; i++) {
            String body = i < bodies.size() ? bodies.get(i) : null;
            body = body == null ? null : body.replace("\r\n", "\n").strip();
            o.getParas().add(para(o, i, clean(at(serials, i)), clean(at(headings, i)), body == null || body.isEmpty() ? null : body));
        }
        return o;
    }

    /** Saves the order for its date; an order with nothing in it removes that date's order. Returns an error or null. */
    @Transactional
    public String save(DailyOrder form, Long userId, String userName) {
        if (form.getOrderDate() == null) return "Select a date.";
        form.getDuties().removeIf(d -> !d.isFilled());
        form.getParas().removeIf(p -> p.getHeading() == null && p.getBody() == null);
        if (form.getParas().size() > MAX_PARAS) return "Too many paragraphs (at most " + MAX_PARAS + ").";
        for (DailyOrderDuty d : form.getDuties()) {
            if (d.getDutyDate() == null) return "Give the date of every duty row that has a name.";
        }
        String text = plainText(form);
        if (text.length() > MAX_LENGTH) return "The order is too long (at most " + MAX_LENGTH + " characters).";

        DailyOrder order = repository.findByOrderDate(form.getOrderDate()).orElse(null);
        boolean empty = form.getParas().isEmpty() && form.getDuties().isEmpty();
        if (empty) {
            if (order != null) repository.delete(order);
            return null;
        }
        if (order == null) {
            order = new DailyOrder();
            order.setOrderDate(form.getOrderDate());
        }
        copyInto(form, order);
        order.setRawText(text);
        order.setUpdatedBy(userId);
        order.setUpdatedByName(userName);
        order.setUpdatedAt(LocalDateTime.now());
        repository.save(order);
        return null;
    }

    // ---------------------------------------------------------------- text

    /** Plain text of the order for the dashboard: *headings* in bold (see toHtml), table cells joined by " · ". */
    public static String plainText(DailyOrder o) {
        StringBuilder sb = new StringBuilder();
        if (o.getIssueNo() != null) sb.append("প্রকাশনার সংখ্যাঃ ").append(bn(o.getIssueNo())).append("\n\n");
        if (o.isHasDuty()) {
            sb.append('*').append(serialPrefix(o.getDutySerial())).append(DUTY_HEADING).append("*\n");
            for (String[] cat : DUTY_CATEGORIES) {
                List<DailyOrderDuty> rows = o.dutyRows(cat[0]).stream().filter(DailyOrderDuty::isFilled).toList();
                if (rows.isEmpty()) continue;
                sb.append('_').append(cat[1]).append("_\n");
                for (DailyOrderDuty d : rows) {
                    sb.append(bnDate(d.getDutyDate())).append(" — ")
                            .append(join(d.getRankLabel(), d.getName())).append('\n');
                }
            }
            sb.append('\n');
        }
        for (DailyOrderPara p : o.getParas()) {
            String head = serialPrefix(p.getSerialNo()) + (p.getHeading() == null ? "" : p.getHeading());
            if (!head.isBlank()) sb.append('*').append(head.strip()).append("*\n");
            if (p.getBody() != null) {
                for (String line : p.getBody().split("\n")) {
                    String t = line.strip();
                    if (t.startsWith("|")) t = String.join(" · ", cells(t));
                    sb.append(t).append('\n');
                }
            }
            sb.append('\n');
        }
        if (o.getSignName() != null) {
            sb.append(o.getSignName());
            if (o.getSignRank() != null) sb.append(", ").append(o.getSignRank());
            if (o.getSignAppt() != null) sb.append(", ").append(o.getSignAppt());
        }
        return sb.toString().strip();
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

    /** A paragraph body as safe HTML: runs of lines starting with "|" become a table (first row = header). */
    public static String bodyHtml(String body) {
        if (body == null || body.isBlank()) return "";
        StringBuilder html = new StringBuilder();
        StringBuilder text = new StringBuilder();
        List<List<String>> table = new ArrayList<>();
        for (String line : body.split("\n", -1)) {
            if (line.strip().startsWith("|")) {
                flushText(html, text);
                table.add(cells(line.strip()));
            } else {
                flushTable(html, table);
                if (!text.isEmpty()) text.append('\n');
                text.append(line);
            }
        }
        flushText(html, text);
        flushTable(html, table);
        return html.toString();
    }

    private static void flushText(StringBuilder html, StringBuilder text) {
        String t = text.toString().strip();
        if (!t.isEmpty()) html.append("<div class=\"ums-do-p\">").append(toHtml(t)).append("</div>");
        text.setLength(0);
    }

    private static void flushTable(StringBuilder html, List<List<String>> table) {
        if (table.isEmpty()) return;
        html.append("<table class=\"ums-do-table\">");
        for (int r = 0; r < table.size(); r++) {
            html.append("<tr>");
            for (String c : table.get(r)) {
                String tag = r == 0 ? "th" : "td";
                html.append('<').append(tag).append('>').append(toHtml(c)).append("</").append(tag).append('>');
            }
            html.append("</tr>");
        }
        html.append("</table>");
        table.clear();
    }

    private static List<String> cells(String line) {
        String t = line.strip();
        if (t.startsWith("|")) t = t.substring(1);
        if (t.endsWith("|")) t = t.substring(0, t.length() - 1);
        List<String> cells = new ArrayList<>();
        for (String c : t.split("\\|", -1)) cells.add(c.strip());
        return cells;
    }

    // ---------------------------------------------------------------- Bangla numbers / dates

    /** Latin digits to Bangla digits (other characters are kept). */
    public static String bn(String s) {
        if (s == null) return null;
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) sb.append(c >= '0' && c <= '9' ? (char) ('০' + (c - '0')) : c);
        return sb.toString();
    }

    /** "০২ ডিসেম্বর ২০২৬" */
    public static String bnDate(LocalDate d) {
        if (d == null) return "";
        return bn(String.format("%02d", d.getDayOfMonth())) + " " + BN_MONTHS[d.getMonthValue() - 1] + " " + bn(String.valueOf(d.getYear()));
    }

    /** A number written in Bangla or Latin digits, plus n, in Bangla digits; null when it is not a number. */
    static String next(String number, int n) {
        if (number == null) return null;
        StringBuilder digits = new StringBuilder();
        for (char c : number.toCharArray()) {
            if (c >= '0' && c <= '9') digits.append(c);
            else if (c >= '০' && c <= '৯') digits.append((char) ('0' + (c - '০')));
        }
        if (digits.isEmpty() || digits.length() > 9) return null;
        return bn(String.valueOf(Long.parseLong(digits.toString()) + n));
    }

    private static String lastSerial(DailyOrder o) {
        String last = o.getDutySerial();
        for (DailyOrderPara p : o.getParas()) if (next(p.getSerialNo(), 0) != null) last = p.getSerialNo();
        return last;
    }

    private static String serialPrefix(String serial) {
        return serial == null ? "" : bn(serial) + "। ";
    }

    // ---------------------------------------------------------------- helpers

    private static void load(DailyOrder o) {
        o.getParas().size();
        o.getDuties().size();
    }

    private static void copyInto(DailyOrder from, DailyOrder to) {
        to.setIssueNo(from.getIssueNo());
        to.setPlace(from.getPlace());
        to.setHeaderLine(from.getHeaderLine());
        to.setDutySerial(from.getDutySerial());
        to.setSignName(from.getSignName());
        to.setSignRank(from.getSignRank());
        to.setSignAppt(from.getSignAppt());
        to.getParas().clear();
        to.getDuties().clear();
        int i = 0;
        for (DailyOrderPara p : from.getParas()) to.getParas().add(para(to, i++, p.getSerialNo(), p.getHeading(), p.getBody()));
        for (String[] cat : DUTY_CATEGORIES) {
            int k = 0;
            for (DailyOrderDuty d : from.dutyRows(cat[0])) {
                to.getDuties().add(duty(to, cat[0], k++, d.getDutyDate(), d.getRankLabel(), d.getName()));
            }
        }
    }

    /** Gives every category DUTY_ROWS rows on the form; empty rows get the next days' dates. */
    private static void padDuties(DailyOrder o, LocalDate day) {
        List<DailyOrderDuty> all = new ArrayList<>();
        for (String[] cat : DUTY_CATEGORIES) {
            List<DailyOrderDuty> rows = new ArrayList<>(o.dutyRows(cat[0]));
            for (int i = 0; rows.size() < DUTY_ROWS; i++) {
                LocalDate date = day.plusDays(i + 1);
                if (rows.stream().noneMatch(r -> date.equals(r.getDutyDate()))) rows.add(duty(o, cat[0], 0, date, null, null));
            }
            rows.sort((a, b) -> a.getDutyDate() == null ? 1 : b.getDutyDate() == null ? -1 : a.getDutyDate().compareTo(b.getDutyDate()));
            for (int i = 0; i < rows.size(); i++) rows.get(i).setSeq(i);
            all.addAll(rows);
        }
        o.getDuties().clear();
        o.getDuties().addAll(all);
    }

    private static DailyOrderPara para(DailyOrder o, int seq, String serial, String heading, String body) {
        DailyOrderPara p = new DailyOrderPara();
        p.setOrder(o);
        p.setSeq(seq);
        p.setSerialNo(serial);
        p.setHeading(heading);
        p.setBody(body);
        return p;
    }

    private static DailyOrderDuty duty(DailyOrder o, String cat, int seq, LocalDate date, String rank, String name) {
        DailyOrderDuty d = new DailyOrderDuty();
        d.setOrder(o);
        d.setCategory(cat);
        d.setSeq(seq);
        d.setDutyDate(date);
        d.setRankLabel(rank);
        d.setName(name);
        return d;
    }

    private static String join(String a, String b) {
        if (a == null) return b == null ? "" : b;
        return b == null ? a : a + " " + b;
    }

    private static String clean(String s) {
        if (s == null) return null;
        s = s.strip();
        return s.isEmpty() ? null : s;
    }

    private static String at(List<String> list, int i) {
        return i < list.size() ? list.get(i) : null;
    }

    private static List<String> list(MultiValueMap<String, String> form, String key) {
        List<String> v = form.get(key);
        return v == null ? List.of() : v;
    }

    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return LocalDate.parse(s.strip());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
