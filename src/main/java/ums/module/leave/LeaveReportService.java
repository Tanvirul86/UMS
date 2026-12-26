package ums.module.leave;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.leave.LeaveApplication.Status;
import ums.module.leave.LeaveApplication.Type;
import ums.module.manpower.ManpowerService;
import ums.module.manpower.ManpowerService.Member;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

/**
 * What the leave pages show besides the workflow: the summary cards, upcoming leave, the monthly calendar and the
 * reports. Read only; every figure comes from leave_application (approved = fromDate..toDate the member is away) and
 * the member's coy / rank from the Manpower State. A report is a list of plain tables, so the page, Print (PDF) and
 * the Excel (CSV) download show the same numbers.
 */
@Service
public class LeaveReportService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final EnumSet<Status> APPROVED = EnumSet.of(Status.APPROVED);
    /** Coy key for members without a coy in the Manpower State. */
    public static final String NO_COY = "NONE";

    @Autowired
    private LeaveApplicationRepository repository;
    @Autowired
    private LeaveService leaveService;
    @Autowired
    private ManpowerService manpower;

    // ------------------------------------------------------------------ rows with the member's coy and rank

    /** A leave with the member's present coy and rank (from the Manpower State; the applicant's rank otherwise). */
    public record Row(LeaveApplication leave, String rank, String rankKey, String coyKey, String coyLabel) {
        public String getName() { return rank == null || rank.isBlank() ? leave.getRequesterName() : rank + " " + leave.getRequesterName(); }
    }

    public record Summary(long onLeave, long upcoming, long dueToday, long overdue) { }

    /** The four cards of the leave dashboard. */
    @Transactional(readOnly = true)
    public Summary summary() {
        return new Summary(leaveService.onLeave(LocalDate.now()).size(), leaveService.upcomingCount(30),
                leaveService.dueToday().size(), leaveService.overdue().size());
    }

    @Transactional(readOnly = true)
    public List<Row> rows(List<LeaveApplication> leaves) {
        Map<Long, Member> members = members();
        return leaves.stream().map(l -> row(l, members)).toList();
    }

    /** Every member of the Manpower State by user id. */
    @Transactional(readOnly = true)
    public Map<Long, Member> members() {
        Map<Long, Member> out = new LinkedHashMap<>();
        manpower.state().coys().forEach(g -> g.members().forEach(m -> out.put(m.userId(), m)));
        return out;
    }

    private static Row row(LeaveApplication l, Map<Long, Member> members) {
        Member m = members.get(l.getUserId());
        if (m == null) return new Row(l, l.getRequesterRank(), null, NO_COY, "");
        String key = m.getCoyKey().isEmpty() ? NO_COY : m.getCoyKey();
        return new Row(l, m.rank(), m.column(), key, m.getCoyLabel());
    }

    /** Coy choices for filters: key and label, then "Coy not set". */
    public static List<String[]> coys() {
        List<String[]> out = new ArrayList<>(ManpowerService.COYS);
        out.add(new String[]{NO_COY, "Coy not set"});
        return out;
    }

    /** Rank choices for filters (Manpower State columns: Offr, JCO, Sgt, Cpl, Lcpl, Snk, NC(E), NC(U)). */
    public static List<String[]> ranks() {
        return ManpowerService.COLUMNS;
    }

    private static boolean matches(Row r, String coy, String rank, Type type) {
        return (coy == null || coy.equals(r.coyKey())) && (rank == null || rank.equals(r.rankKey()))
                && (type == null || type == r.leave().getLeaveType());
    }

    // ------------------------------------------------------------------ calendar

    public record Day(LocalDate date, boolean inMonth, int count, boolean high, boolean today, String names) { }

    public record Calendar(YearMonth month, List<String> weekdays, List<List<Day>> weeks, int threshold, boolean autoThreshold,
                           double average, int max, List<Row> periods, LocalDate selected, List<Row> selectedRows) { }

    /**
     * The month's approved leave: members on leave each day (after the coy / rank / type filters). A day is
     * highlighted when its count reaches the threshold: the one given, else 1.5 x the month's daily average
     * (at least 2), so it marks days well above the usual for the month.
     */
    @Transactional(readOnly = true)
    public Calendar calendar(YearMonth month, String coy, String rank, Type type, Integer high, LocalDate selected) {
        LocalDate first = month.atDay(1), last = month.atEndOfMonth(), today = LocalDate.now();
        List<Row> periods = approvedIn(first, last).stream().filter(r -> matches(r, coy, rank, type)).toList();

        Map<LocalDate, List<Row>> byDay = new HashMap<>();
        for (Row r : periods) {
            LocalDate a = r.leave().getFromDate().isBefore(first) ? first : r.leave().getFromDate();
            LocalDate b = r.leave().getToDate().isAfter(last) ? last : r.leave().getToDate();
            for (LocalDate d = a; !d.isAfter(b); d = d.plusDays(1)) byDay.computeIfAbsent(d, k -> new ArrayList<>()).add(r);
        }
        int total = 0, max = 0;
        for (LocalDate d = first; !d.isAfter(last); d = d.plusDays(1)) {
            int n = byDay.getOrDefault(d, List.of()).size();
            total += n;
            max = Math.max(max, n);
        }
        double average = (double) total / month.lengthOfMonth();
        boolean auto = high == null || high < 1;
        int threshold = auto ? Math.max(2, (int) Math.ceil(average * 1.5)) : high;

        List<String> weekdays = new ArrayList<>();
        for (int i = 0; i < 7; i++) weekdays.add(DayOfWeek.SATURDAY.plus(i).getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
        List<List<Day>> weeks = new ArrayList<>();
        LocalDate start = first;
        while (start.getDayOfWeek() != DayOfWeek.SATURDAY) start = start.minusDays(1); // weeks start on Saturday
        for (LocalDate d = start; !d.isAfter(last) || d.getDayOfWeek() != DayOfWeek.SATURDAY; d = d.plusDays(1)) {
            if (d.getDayOfWeek() == DayOfWeek.SATURDAY) weeks.add(new ArrayList<>());
            boolean in = !d.isBefore(first) && !d.isAfter(last);
            List<Row> on = in ? byDay.getOrDefault(d, List.of()) : List.of();
            String names = on.stream().map(Row::getName).limit(25).collect(Collectors.joining(", "))
                    + (on.size() > 25 ? " and " + (on.size() - 25) + " more" : "");
            weeks.get(weeks.size() - 1).add(new Day(d, in, on.size(), in && !on.isEmpty() && on.size() >= threshold, d.equals(today), names));
        }
        LocalDate sel = selected != null && !selected.isBefore(first) && !selected.isAfter(last) ? selected : null;
        List<Row> selRows = sel == null ? List.of() : byDay.getOrDefault(sel, List.of());
        return new Calendar(month, weekdays, weeks, threshold, auto, Math.round(average * 10) / 10.0, max, periods, sel, selRows);
    }

    private List<Row> approvedIn(LocalDate first, LocalDate last) {
        return rows(repository.findByStatusInAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByFromDateAscIdAsc(APPROVED, last, first));
    }

    // ------------------------------------------------------------------ reports

    /** A plain table: numeric = column indexes shown right-aligned; footer = a totals row or null. */
    public record Table(String title, List<String> headers, List<List<String>> rows, Set<Integer> numeric, List<String> footer) {
        public boolean isNumeric(int col) { return numeric.contains(col); }
    }

    public record Report(String kind, String title, String period, List<Table> tables) { }

    public static final List<String[]> KINDS = List.of(
            new String[]{"monthly", "Monthly Leave Report"}, new String[]{"yearly", "Yearly Leave Report"},
            new String[]{"member", "Member-wise Leave History"}, new String[]{"coy", "Company-wise Statistics"},
            new String[]{"type", "Leave Type-wise Statistics"});

    /** Approved leave overlapping the month, member by member, with totals by type and coy. */
    @Transactional(readOnly = true)
    public Report monthly(YearMonth month) {
        LocalDate first = month.atDay(1), last = month.atEndOfMonth();
        List<Row> rows = approvedIn(first, last);
        List<List<String>> body = new ArrayList<>();
        long totalDays = 0;
        int ser = 0;
        for (Row r : rows) {
            LeaveApplication l = r.leave();
            long inMonth = days(l, first, last);
            totalDays += inMonth;
            body.add(List.of(String.valueOf(++ser), nz(l.getRequesterNo()), nz(r.rank()), nz(l.getRequesterName()), nz(r.coyLabel()),
                    l.getLeaveType().getLabel(), l.getFromDate().format(DAY), l.getToDate().format(DAY),
                    String.valueOf(inMonth), String.valueOf(l.getDays()), returnText(l)));
        }
        Table main = new Table("Members on leave", List.of("Ser", "Army / BA No", "Rank", "Name", "Coy", "Leave", "From", "To",
                "Days in month", "Total days", "Return"), body, Set.of(0, 8, 9),
                rows.isEmpty() ? null : List.of("", "", "", "Total", "", "", "", "", String.valueOf(totalDays), "", ""));
        String period = month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear();
        return new Report("monthly", "Monthly Leave Report", period,
                List.of(main, byType(rows, first, last, "By leave type"), byCoy(rows, first, last, "By coy")));
    }

    /** Month by month for the year: applications, approved leave started, members away and leave days, by type. */
    @Transactional(readOnly = true)
    public Report yearly(int year) {
        LocalDate first = LocalDate.of(year, 1, 1), last = LocalDate.of(year, 12, 31);
        List<Row> approved = approvedIn(first, last);
        List<LeaveApplication> made = repository.findByFromDateBetweenOrderByFromDateAscIdAsc(first, last);
        List<String> headers = new ArrayList<>(List.of("Month", "Applications", "Approved leave starting", "Members on leave", "Leave days"));
        for (Type t : Type.values()) headers.add(t.getLabel() + " days");
        Set<Integer> numeric = new HashSet<>();
        for (int i = 1; i < headers.size(); i++) numeric.add(i);

        List<List<String>> body = new ArrayList<>();
        long[] totals = new long[headers.size()];
        Set<Long> allMembers = new HashSet<>();
        for (int m = 1; m <= 12; m++) {
            YearMonth ym = YearMonth.of(year, m);
            LocalDate a = ym.atDay(1), b = ym.atEndOfMonth();
            long apps = made.stream().filter(l -> !l.getFromDate().isBefore(a) && !l.getFromDate().isAfter(b)).count();
            long started = approved.stream().filter(r -> !r.leave().getFromDate().isBefore(a) && !r.leave().getFromDate().isAfter(b)).count();
            Set<Long> members = new HashSet<>();
            long days = 0;
            Map<Type, Long> byType = new EnumMap<>(Type.class);
            for (Row r : approved) {
                long d = days(r.leave(), a, b);
                if (d == 0) continue;
                members.add(r.leave().getUserId());
                days += d;
                byType.merge(r.leave().getLeaveType(), d, Long::sum);
            }
            allMembers.addAll(members);
            List<String> line = new ArrayList<>(List.of(ym.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                    String.valueOf(apps), String.valueOf(started), String.valueOf(members.size()), String.valueOf(days)));
            totals[1] += apps;
            totals[2] += started;
            totals[4] += days;
            int c = 5;
            for (Type t : Type.values()) {
                long v = byType.getOrDefault(t, 0L);
                line.add(String.valueOf(v));
                totals[c++] += v;
            }
            body.add(line);
        }
        List<String> footer = new ArrayList<>(List.of("Total", String.valueOf(totals[1]), String.valueOf(totals[2]),
                allMembers.size() + " different", String.valueOf(totals[4])));
        for (int c = 5; c < headers.size(); c++) footer.add(String.valueOf(totals[c]));
        Table main = new Table("Month by month", headers, body, numeric, footer);
        return new Report("yearly", "Yearly Leave Report", String.valueOf(year),
                List.of(main, byType(approved, first, last, "By leave type"), byCoy(approved, first, last, "By coy")));
    }

    /** Every application of one member with its outcome, and the approved days per year and type. */
    @Transactional(readOnly = true)
    public Report member(Long userId) {
        List<LeaveApplication> all = repository.findByUserIdOrderByFromDateDescIdDesc(userId);
        Member m = members().get(userId);
        String who = m != null ? m.rank() + " " + m.name() + " (" + m.armyNo() + ")"
                : all.isEmpty() ? "Member" : all.get(0).getDisplayName() + " (" + nz(all.get(0).getRequesterNo()) + ")";
        List<List<String>> body = new ArrayList<>();
        int ser = 0;
        for (LeaveApplication l : all) {
            body.add(List.of(String.valueOf(++ser), l.getLeaveType().getLabel(), l.getFromDate().format(DAY), l.getToDate().format(DAY),
                    String.valueOf(l.getDays()), statusText(l), nz(l.getDecidedByName()),
                    l.getStatus() == Status.APPROVED ? returnText(l) : "", changeText(l), nz(l.getReason())));
        }
        Table apps = new Table("Applications", List.of("Ser", "Leave", "From", "To", "Days", "Status", "Decided by", "Return",
                "Changes", "Reason"), body, Set.of(0, 4), null);

        TreeMap<Integer, Map<Type, Long>> perYear = new TreeMap<>(Comparator.reverseOrder());
        for (LeaveApplication l : all) {
            if (l.getStatus() != Status.APPROVED) continue;
            for (int y = l.getFromDate().getYear(); y <= l.getToDate().getYear(); y++) {
                perYear.computeIfAbsent(y, k -> new EnumMap<>(Type.class))
                        .merge(l.getLeaveType(), LeaveBalanceService.daysIn(l.getFromDate(), l.getToDate(), y), Long::sum);
            }
        }
        List<String> headers = new ArrayList<>(List.of("Year"));
        for (Type t : Type.values()) headers.add(t.getLabel());
        headers.add("Total");
        List<List<String>> years = new ArrayList<>();
        perYear.forEach((y, map) -> {
            List<String> line = new ArrayList<>(List.of(String.valueOf(y)));
            long sum = 0;
            for (Type t : Type.values()) {
                long v = map.getOrDefault(t, 0L);
                sum += v;
                line.add(String.valueOf(v));
            }
            line.add(String.valueOf(sum));
            years.add(line);
        });
        Set<Integer> numeric = new HashSet<>();
        for (int i = 1; i < headers.size(); i++) numeric.add(i);
        Table summary = new Table("Approved leave days by year", headers, years, numeric, null);
        return new Report("member", "Member-wise Leave History", who, List.of(apps, summary));
    }

    /** Per coy for the period: held, members who went on leave, approved leave, leave days. */
    @Transactional(readOnly = true)
    public Report coy(int year, Integer month) {
        LocalDate[] p = period(year, month);
        List<Row> rows = approvedIn(p[0], p[1]);
        Map<String, Integer> held = new HashMap<>();
        members().values().forEach(m -> held.merge(m.getCoyKey().isEmpty() ? NO_COY : m.getCoyKey(), 1, Integer::sum));
        List<List<String>> body = new ArrayList<>();
        long tHeld = 0, tMembers = 0, tLeaves = 0, tDays = 0;
        for (String[] c : coys()) {
            List<Row> mine = rows.stream().filter(r -> r.coyKey().equals(c[0])).toList();
            int h = held.getOrDefault(c[0], 0);
            if (h == 0 && mine.isEmpty()) continue;
            long members = mine.stream().map(r -> r.leave().getUserId()).distinct().count();
            long days = mine.stream().mapToLong(r -> days(r.leave(), p[0], p[1])).sum();
            body.add(List.of(c[1], String.valueOf(h), String.valueOf(members), percent(members, h), String.valueOf(mine.size()),
                    String.valueOf(days), members == 0 ? "0" : String.format(Locale.ENGLISH, "%.1f", (double) days / members)));
            tHeld += h;
            tMembers += members;
            tLeaves += mine.size();
            tDays += days;
        }
        Table t = new Table("By coy", List.of("Coy", "Held", "Members on leave", "% of held", "Approved leave", "Leave days",
                "Days per member on leave"), body, Set.of(1, 2, 3, 4, 5, 6),
                List.of("Total", String.valueOf(tHeld), String.valueOf(tMembers), percent(tMembers, tHeld), String.valueOf(tLeaves),
                        String.valueOf(tDays), tMembers == 0 ? "0" : String.format(Locale.ENGLISH, "%.1f", (double) tDays / tMembers)));
        return new Report("coy", "Company-wise Leave Statistics", periodLabel(year, month), List.of(t));
    }

    /** Per leave type for the period: applications by outcome (by first day), members and approved days. */
    @Transactional(readOnly = true)
    public Report type(int year, Integer month) {
        LocalDate[] p = period(year, month);
        List<LeaveApplication> made = repository.findByFromDateBetweenOrderByFromDateAscIdAsc(p[0], p[1]);
        List<Row> approved = approvedIn(p[0], p[1]);
        List<List<String>> body = new ArrayList<>();
        long[] tot = new long[8];
        for (Type t : Type.values()) {
            List<LeaveApplication> mine = made.stream().filter(l -> l.getLeaveType() == t).toList();
            long[] v = {mine.size(), count(mine, Status.APPROVED), count(mine, Status.REJECTED), count(mine, Status.CANCELLED),
                    count(mine, Status.PENDING), 0, 0};
            List<Row> on = approved.stream().filter(r -> r.leave().getLeaveType() == t).toList();
            v[5] = on.stream().map(r -> r.leave().getUserId()).distinct().count();
            v[6] = on.stream().mapToLong(r -> days(r.leave(), p[0], p[1])).sum();
            List<String> line = new ArrayList<>(List.of(t.getLabel()));
            for (int i = 0; i < 7; i++) {
                line.add(String.valueOf(v[i]));
                tot[i] += v[i];
            }
            body.add(line);
        }
        List<String> footer = new ArrayList<>(List.of("Total"));
        for (int i = 0; i < 7; i++) footer.add(i == 5 ? "" : String.valueOf(tot[i]));
        Table t = new Table("By leave type", List.of("Leave", "Applications", "Approved", "Rejected", "Cancelled", "Pending",
                "Members on leave", "Approved days"), body, Set.of(1, 2, 3, 4, 5, 6, 7), footer);
        return new Report("type", "Leave Type-wise Statistics", periodLabel(year, month), List.of(t));
    }

    /** The report as CSV for Excel: UTF-8 with BOM, each table under its title; cells that Excel would run as a formula are quoted with '. */
    public static String csv(Report r) {
        StringBuilder sb = new StringBuilder("﻿");
        line(sb, List.of(r.title(), r.period()));
        for (Table t : r.tables()) {
            sb.append("\r\n");
            line(sb, List.of(t.title()));
            line(sb, t.headers());
            t.rows().forEach(row -> line(sb, row));
            if (t.footer() != null) line(sb, t.footer());
        }
        return sb.toString();
    }

    private static void line(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            String c = cells.get(i) == null ? "" : cells.get(i);
            if (!c.isEmpty() && "=+-@\t\r".indexOf(c.charAt(0)) >= 0 && !c.matches("-?\\d+(\\.\\d+)?")) c = "'" + c;
            sb.append('"').append(c.replace("\"", "\"\"")).append('"');
        }
        sb.append("\r\n");
    }

    // ------------------------------------------------------------------ helpers

    private static Table byType(List<Row> rows, LocalDate first, LocalDate last, String title) {
        List<List<String>> body = new ArrayList<>();
        long tl = 0, td = 0;
        for (Type t : Type.values()) {
            List<Row> mine = rows.stream().filter(r -> r.leave().getLeaveType() == t).toList();
            long members = mine.stream().map(r -> r.leave().getUserId()).distinct().count();
            long days = mine.stream().mapToLong(r -> days(r.leave(), first, last)).sum();
            body.add(List.of(t.getLabel(), String.valueOf(members), String.valueOf(mine.size()), String.valueOf(days)));
            tl += mine.size();
            td += days;
        }
        long allMembers = rows.stream().map(r -> r.leave().getUserId()).distinct().count();
        return new Table(title, List.of("Leave", "Members", "Approved leave", "Leave days"), body, Set.of(1, 2, 3),
                List.of("Total", String.valueOf(allMembers), String.valueOf(tl), String.valueOf(td)));
    }

    private static Table byCoy(List<Row> rows, LocalDate first, LocalDate last, String title) {
        List<List<String>> body = new ArrayList<>();
        for (String[] c : coys()) {
            List<Row> mine = rows.stream().filter(r -> r.coyKey().equals(c[0])).toList();
            if (mine.isEmpty()) continue;
            long members = mine.stream().map(r -> r.leave().getUserId()).distinct().count();
            long days = mine.stream().mapToLong(r -> days(r.leave(), first, last)).sum();
            body.add(List.of(c[1], String.valueOf(members), String.valueOf(mine.size()), String.valueOf(days)));
        }
        return new Table(title, List.of("Coy", "Members", "Approved leave", "Leave days"), body, Set.of(1, 2, 3), null);
    }

    /** Days of the leave inside [first, last]. */
    private static long days(LeaveApplication l, LocalDate first, LocalDate last) {
        LocalDate a = l.getFromDate().isBefore(first) ? first : l.getFromDate();
        LocalDate b = l.getToDate().isAfter(last) ? last : l.getToDate();
        return b.isBefore(a) ? 0 : b.toEpochDay() - a.toEpochDay() + 1;
    }

    private static long count(List<LeaveApplication> list, Status s) {
        return list.stream().filter(l -> l.getStatus() == s).count();
    }

    private static LocalDate[] period(int year, Integer month) {
        if (month == null) return new LocalDate[]{LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31)};
        YearMonth ym = YearMonth.of(year, month);
        return new LocalDate[]{ym.atDay(1), ym.atEndOfMonth()};
    }

    private static String periodLabel(int year, Integer month) {
        return month == null ? String.valueOf(year) : YearMonth.of(year, month).getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + year;
    }

    private static String percent(long part, long whole) {
        return whole == 0 ? "-" : String.format(Locale.ENGLISH, "%.1f%%", 100.0 * part / whole);
    }

    private static String statusText(LeaveApplication l) {
        String s = l.getStatus().name().charAt(0) + l.getStatus().name().substring(1).toLowerCase(Locale.ROOT);
        return l.getRemarks() == null ? s : s + " (" + l.getRemarks() + ")";
    }

    /** "Joined 12 Dec 2026 (2 days late)", "Overdue 3 days (due 10 Dec 2026)", "Due 12 Dec 2026". */
    private static String returnText(LeaveApplication l) {
        if (l.isJoined()) {
            long late = l.getDaysLate();
            return "Joined " + l.getJoinedOn().format(DAY) + (late > 0 ? " (" + late + (late == 1 ? " day late)" : " days late)") : "");
        }
        long over = l.getOverdueDays();
        if (over > 0) return "Overdue " + over + (over == 1 ? " day" : " days") + " (due " + l.getExpectedReturn().format(DAY) + ")";
        return "Due " + l.getExpectedReturn().format(DAY);
    }

    private static String changeText(LeaveApplication l) {
        if (l.isExtended()) return "Extended (first to " + l.getOriginalToDate().format(DAY) + ")";
        if (l.isCurtailed()) return "Cut short (first to " + l.getOriginalToDate().format(DAY) + ")";
        return "";
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
