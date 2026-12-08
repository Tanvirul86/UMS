package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.ParadeCustomRow;
import ums.model.ParadeEntry;
import ums.model.ParadeReport;
import ums.repo.ParadeCustomRowRepository;
import ums.repo.ParadeEntryRepository;
import ums.repo.ParadeReportRepository;
import ums.service.ParadeLayout.Column;
import ums.service.ParadeLayout.Row;
import ums.service.ParadeLayout.Section;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * The daily morning parade state (layout: ParadeLayout). Sums, for every column:
 * <pre>
 * মোট প্যারেডে হাজির = the parade rows       নিয়োগ জনবল = the duty rows
 * উপস্থিত জনবল = মোট প্যারেডে হাজির + নিয়োগ জনবল
 * অনুপস্থিত জনবল = the leave / course / hospital rows      সর্বমোট জনবল = উপস্থিত + অনুপস্থিত
 * </pre>
 * and the total columns add the companies' columns of each rank group, the grand total all of them.
 * The dashboard's Held / Present / Absent come from today's সর্বমোট / উপস্থিত / অনুপস্থিত.
 */
@Service
public class ParadeStateService {

    public static final int MAX = 9999;
    public static final int MAX_LABEL = 100;
    public static final int MAX_CUSTOM_ROWS = 40;

    @Autowired
    private ParadeEntryRepository entries;
    @Autowired
    private ParadeReportRepository reports;
    @Autowired
    private ParadeCustomRowRepository customRows;

    /** One line of the table: the row, then its numbers for every entry column, the rank totals and the grand total. */
    public record GridRow(Row row, int[] cells) {
        public int grand() { return cells[cells.length - 1]; }
    }

    /** The whole table for a date. */
    public record Grid(List<GridRow> rows) {
        public int value(String rowKey) {
            return rows.stream().filter(r -> r.row().key().equals(rowKey)).findFirst().map(GridRow::grand).orElse(0);
        }
    }

    /** Held / present / absent, employment (নিয়োগ জনবল), P/Lve (বাৎসরিক ছুটি) and C/Lve (সাময়িক ছুটি) of a reported date (dashboard). */
    public record Summary(int held, int present, int absent, int employed, int annualLeave, int casualLeave) { }

    @Transactional(readOnly = true)
    public Optional<ParadeReport> report(LocalDate date) {
        return date == null ? Optional.empty() : reports.findById(date);
    }

    @Transactional(readOnly = true)
    public List<LocalDate> recentDates() {
        return reports.findTop30ByOrderByStateDateDesc().stream().map(ParadeReport::getStateDate).toList();
    }

    /** The latest reported date before this one (to start a new day from), or empty. */
    @Transactional(readOnly = true)
    public Optional<LocalDate> previousDate(LocalDate date) {
        return reports.findFirstByStateDateLessThanOrderByStateDateDesc(date).map(ParadeReport::getStateDate);
    }

    /** The typed numbers of a date, keyed "row|col". */
    @Transactional(readOnly = true)
    public Map<String, Integer> values(LocalDate date) {
        Map<String, Integer> values = new HashMap<>();
        if (date != null) entries.findByStateDate(date).forEach(e -> values.put(e.getRowKey() + "|" + e.getColKey(), e.getValue()));
        return values;
    }

    /** The rows added to a date's state (key -> label), in the order they were added. */
    @Transactional(readOnly = true)
    public Map<String, String> customRows(LocalDate date) {
        Map<String, String> rows = new LinkedHashMap<>();
        if (date != null) customRows.findByStateDateOrderById(date).forEach(r -> rows.put(r.getRowKey(), r.getLabel()));
        return rows;
    }

    /** The added rows in the form (fields "x.<row>" = label, which may be blank). */
    public static Map<String, String> customRows(Map<String, String> form) {
        Map<String, String> rows = new LinkedHashMap<>();
        form.forEach((k, v) -> {
            if (k.startsWith("x.") && ParadeLayout.customSection(k.substring(2)) != null) rows.put(k.substring(2), v == null ? "" : v.trim());
        });
        return rows;
    }

    @Transactional(readOnly = true)
    public Optional<Summary> summary(LocalDate date) {
        if (report(date).isEmpty()) return Optional.empty();
        Grid grid = grid(values(date), ParadeLayout.rows(customRows(date)));
        return Optional.of(new Summary(grid.value("grand"), grid.value("present"), grid.value("absent"),
                grid.value("employed"), grid.value("a_annual"), grid.value("a_casual")));
    }

    /** Works out the sum rows and the total columns from the typed numbers ("row|col" -> value). */
    public static Grid grid(Map<String, Integer> values, List<Row> rows) {
        List<Column> cols = ParadeLayout.COLUMNS;
        int n = cols.size();
        int width = n + ParadeLayout.TOTALS.size() + 1;
        Map<String, int[]> byRow = new LinkedHashMap<>();
        int[] parade = new int[n], duty = new int[n], away = new int[n];
        List<GridRow> out = new ArrayList<>();
        for (Row row : rows) {
            int[] cells = new int[width];
            if (row.isInput()) {
                for (int i = 0; i < n; i++) {
                    cells[i] = values.getOrDefault(row.key() + "|" + cols.get(i).key(), 0);
                    int[] acc = row.section() == Section.PARADE ? parade : row.section() == Section.DUTY ? duty : away;
                    acc[i] += cells[i];
                }
            } else {
                for (int i = 0; i < n; i++) {
                    cells[i] = switch (row.key()) {
                        case "total_parade" -> parade[i];
                        case "employed" -> duty[i];
                        case "present" -> parade[i] + duty[i];
                        case "absent" -> away[i];
                        default -> parade[i] + duty[i] + away[i]; // grand
                    };
                }
            }
            int grand = 0;
            for (int t = 0; t < ParadeLayout.TOTALS.size(); t++) {
                String rank = ParadeLayout.TOTALS.get(t)[0];
                int sum = 0;
                for (int i = 0; i < n; i++) if (cols.get(i).rank().equals(rank)) sum += cells[i];
                cells[n + t] = sum;
                grand += sum;
            }
            cells[width - 1] = grand;
            byRow.put(row.key(), cells);
            out.add(new GridRow(row, cells));
        }
        return new Grid(out);
    }

    /**
     * Saves a date's numbers from the form (fields "v.<row>.<col>"; empty = 0) and its added rows ("x.<row>" = label). Replaces whatever the date had.
     * Returns an error or null.
     */
    @Transactional
    public String save(LocalDate date, Map<String, String> form, String userName) {
        if (date == null) return "Select the date.";
        Map<String, String> custom = customRows(form);
        Map<String, Integer> values = new LinkedHashMap<>();
        for (Map.Entry<String, String> f : form.entrySet()) {
            if (!f.getKey().startsWith("v.")) continue;
            String[] parts = f.getKey().split("\\.", 3);
            if (parts.length != 3 || !(ParadeLayout.isInputRow(parts[1]) || custom.containsKey(parts[1])) || !ParadeLayout.isColumn(parts[2])) continue;
            String raw = f.getValue() == null ? "" : f.getValue().trim();
            if (raw.isEmpty()) continue;
            int v;
            try {
                v = Integer.parseInt(raw);
            } catch (NumberFormatException ex) {
                return "\"" + raw + "\" is not a whole number (" + label(parts[1], custom) + ").";
            }
            if (v < 0 || v > MAX) return "Numbers must be between 0 and " + MAX + " (" + label(parts[1], custom) + ").";
            if (v > 0) values.put(parts[1] + "|" + parts[2], v);
        }
        // an added row left without a name: dropped when empty, otherwise its numbers would be lost
        for (Iterator<Map.Entry<String, String>> it = custom.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, String> row = it.next();
            if (row.getValue().length() > MAX_LABEL) return "The name of an added row can have at most " + MAX_LABEL + " letters.";
            if (!row.getValue().isEmpty()) continue;
            if (values.keySet().stream().anyMatch(k -> k.startsWith(row.getKey() + "|"))) return "Write a name for the added row.";
            it.remove();
        }
        if (custom.size() > MAX_CUSTOM_ROWS) return "At most " + MAX_CUSTOM_ROWS + " rows can be added.";
        entries.deleteByDate(date);
        customRows.deleteByDate(date);
        custom.forEach((key, label) -> {
            ParadeCustomRow row = new ParadeCustomRow();
            row.setStateDate(date);
            row.setRowKey(key);
            row.setLabel(label);
            customRows.save(row);
        });
        for (Map.Entry<String, Integer> e : values.entrySet()) {
            String[] key = e.getKey().split("\\|");
            ParadeEntry entry = new ParadeEntry();
            entry.setStateDate(date);
            entry.setRowKey(key[0]);
            entry.setColKey(key[1]);
            entry.setValue(e.getValue());
            entries.save(entry);
        }
        ParadeReport report = reports.findById(date).orElseGet(ParadeReport::new);
        report.setStateDate(date);
        report.setUpdatedByName(userName);
        report.setUpdatedAt(LocalDateTime.now());
        reports.save(report);
        return null;
    }

    private static String label(String rowKey, Map<String, String> custom) {
        if (custom.containsKey(rowKey)) return custom.get(rowKey);
        return ParadeLayout.ROWS.stream().filter(r -> r.key().equals(rowKey)).findFirst().map(Row::label).orElse(rowKey);
    }
}
