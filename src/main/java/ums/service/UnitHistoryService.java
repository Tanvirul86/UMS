package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;
import ums.model.UnitHistory;
import ums.repo.UnitHistoryRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Unit History page. Its text is one document with a light markup (see toHtml), edited on the page by
 * whoever has "unit-history" EDIT.
 */
@Service
public class UnitHistoryService {

    public static final int MAX_LENGTH = 200000;

    @Autowired
    private UnitHistoryRepository repository;

    @Transactional(readOnly = true)
    public Optional<UnitHistory> get() {
        return repository.findFirstByOrderByIdAsc();
    }

    /** Saves the text; an empty text removes the history. Returns an error or null. */
    @Transactional
    public String save(String text, Long userId, String userName) {
        String body = text == null ? "" : text.replace("\r\n", "\n").strip();
        if (body.length() > MAX_LENGTH) return "The text is too long (at most " + MAX_LENGTH + " characters).";
        UnitHistory history = repository.findFirstByOrderByIdAsc().orElse(null);
        if (body.isEmpty()) {
            if (history != null) repository.delete(history);
            return null;
        }
        if (history == null) history = new UnitHistory();
        history.setRawText(body);
        history.setUpdatedBy(userId);
        history.setUpdatedByName(userName);
        history.setUpdatedAt(LocalDateTime.now());
        repository.save(history);
        return null;
    }

    /**
     * Renders the markup as safe HTML (everything is escaped first):
     * <pre>
     * # Title                 -> page title
     * ## 1. Section           -> section heading
     * ### a. Sub-section      -> sub-section heading
     * > note                  -> small centred note (e.g. the security classification)
     * | head | head |         -> table; the first row of a block is the header
     * | cell | cell |
     * *text*                  -> bold
     * </pre>
     * Other lines are paragraphs; a blank line starts a new paragraph.
     */
    public static String toHtml(String text) {
        StringBuilder html = new StringBuilder();
        List<String> paragraph = new ArrayList<>();
        List<String> table = new ArrayList<>();
        if (text == null) return "";
        for (String raw : text.replace("\r", "").split("\n")) {
            String line = raw.strip();
            boolean isRow = line.startsWith("|");
            if (!isRow) flushTable(table, html);
            if (line.isEmpty()) {
                flushParagraph(paragraph, html);
            } else if (isRow) {
                flushParagraph(paragraph, html);
                table.add(line);
            } else if (line.startsWith("### ")) {
                flushParagraph(paragraph, html);
                html.append("<h4 class=\"ums-uh-h4\">").append(inline(line.substring(4))).append("</h4>\n");
            } else if (line.startsWith("## ")) {
                flushParagraph(paragraph, html);
                html.append("<h3 class=\"ums-uh-h3\">").append(inline(line.substring(3))).append("</h3>\n");
            } else if (line.startsWith("# ")) {
                flushParagraph(paragraph, html);
                html.append("<h2 class=\"ums-uh-h2\">").append(inline(line.substring(2))).append("</h2>\n");
            } else if (line.startsWith("> ")) {
                flushParagraph(paragraph, html);
                html.append("<p class=\"ums-uh-note\">").append(inline(line.substring(2))).append("</p>\n");
            } else {
                paragraph.add(line);
            }
        }
        flushTable(table, html);
        flushParagraph(paragraph, html);
        return html.toString();
    }

    private static void flushParagraph(List<String> lines, StringBuilder html) {
        if (lines.isEmpty()) return;
        html.append("<p>");
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) html.append("<br>");
            html.append(inline(lines.get(i)));
        }
        html.append("</p>\n");
        lines.clear();
    }

    private static void flushTable(List<String> rows, StringBuilder html) {
        if (rows.isEmpty()) return;
        html.append("<div class=\"table-responsive\"><table class=\"table table-sm table-bordered ums-uh-table ums-no-pager\">\n");
        boolean header = true;
        for (String row : rows) {
            String body = row.replaceAll("^\\|", "").replaceAll("\\|$", "");
            if (body.replaceAll("[\\s|:-]", "").isEmpty()) continue; // |---|---| separator
            String[] cells = body.split("\\|", -1);
            String tag = header ? "th" : "td";
            html.append(header ? "<thead><tr>" : "<tr>");
            for (String cell : cells) {
                html.append('<').append(tag).append('>').append(inline(cell.strip())).append("</").append(tag).append('>');
            }
            html.append(header ? "</tr></thead><tbody>\n" : "</tr>\n");
            header = false;
        }
        html.append(header ? "" : "</tbody>").append("</table></div>\n");
        rows.clear();
    }

    private static String inline(String s) {
        return HtmlUtils.htmlEscape(s).replaceAll("(?<![\\w*])\\*([^*\\n]+?)\\*(?![\\w*])", "<strong>$1</strong>");
    }
}
