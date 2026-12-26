package ums.module.dutyallot;

import ums.module.leave.LeaveApplication;
import ums.module.leave.LeaveApplicationRepository;
import ums.module.leave.LeaveService;
import ums.module.manpower.ManpowerService;
import ums.module.manpower.MemberInfo;
import ums.module.manpower.MemberInfoRepository;
import ums.module.paradestate.ParadeLayout;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.manpower.ManpowerService.Member;
import ums.module.paradestate.ParadeLayout.Row;
import ums.module.paradestate.ParadeLayout.Section;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Duty allotment from the Manpower State. The duties are the duty rows of the parade state; how many of which rank
 * each needs a day is set once (DutyRequirement). The automatic allotment picks, for each place, the member of that
 * rank who has done the least duty in the last 30 days (points per day present, so a member back from leave does not
 * get every duty), and of equal members the one who has done this duty least. Left out: members on approved leave,
 * exempt members, members taken off a duty by hand that day (DutyExcuse) and, where possible, members on duty the
 * day before or the day after. A fixed duty is not picked every day: its holders (DutyHolder, picked once) keep it
 * until released by hand, and a replacement covers only the days a holder is away. The day's allotment and approved
 * leave then fill the parade state (paradeFill).
 */
@Service
public class DutyAllotService {

    /** Days counted for fairness (the days before the allotted date). */
    public static final int WINDOW = 30;
    public static final int MAX_NEEDED = 99;
    public static final int MAX_POINTS = 5;

    /** Leave type -> parade state absent row. The other absent rows (course, hospital, ...) are not kept in the app. */
    private static final Map<LeaveApplication.Type, String> LEAVE_ROWS = Map.of(
            LeaveApplication.Type.P_LVE, "a_annual",
            LeaveApplication.Type.C_LVE, "a_casual",
            LeaveApplication.Type.R_LVE, "a_recreation",
            LeaveApplication.Type.SICK, "a_medical",
            LeaveApplication.Type.OTHER, "a_other");

    /** Manpower coy -> parade state unit (column prefix). */
    private static final Map<String, String> COY_UNITS = Map.of(
            "BHQ", "bhq", "HQ", "hq", "OP", "op", "RDO", "radio", "EME", "eme");

    /** The parade state unit (column prefix) of a Manpower coy key, or null. */
    public static String paradeUnit(String coy) {
        return coy == null ? null : COY_UNITS.get(coy);
    }

    @Autowired
    private DutyRequirementRepository requirements;
    @Autowired
    private DutyAssignmentRepository assignments;
    @Autowired
    private MemberInfoRepository infos;
    @Autowired
    private ManpowerService manpower;
    @Autowired
    private LeaveService leaveService;
    @Autowired
    private LeaveApplicationRepository leaves;
    @Autowired
    private DutyExcuseRepository excuses;
    @Autowired
    private DutyHolderRepository holders;

    // ------------------------------------------------------------------ records for the pages

    /** A member's duty in the WINDOW days before a date. */
    public record Stat(int count, int points, LocalDate last, String lastDuty, Map<String, Integer> byDuty) {
        static final Stat NONE = new Stat(0, 0, null, null, Map.of());

        /** The duties done, most first: "কোয়ার্টার গার্ড ×2, পিকেট ডিউটি". */
        public String getDuties() {
            return byDuty.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .map(e -> e.getKey() + (e.getValue() > 1 ? " ×" + e.getValue() : ""))
                    .collect(Collectors.joining(", "));
        }
    }

    /** One duty's requirement: needed per rank key, coy (null = any), trades (null = any), points and fixed. */
    public record ReqRow(Row duty, Map<String, Integer> needed, String coy, String trade, int points, boolean fixed) {
        public int getTotal() { return needed.values().stream().mapToInt(Integer::intValue).sum(); }

        public boolean isSet() { return getTotal() > 0; }

        /** "1 Cpl, 6 Snk". */
        public String getRanksLabel() {
            return needed.entrySet().stream().filter(e -> e.getValue() > 0)
                    .map(e -> e.getValue() + " " + e.getKey()).collect(Collectors.joining(", "));
        }
    }

    /** One allotted member; holder = keeps this (fixed) duty, not a replacement for the day. */
    public record Slot(DutyAssignment assignment, Member member, Stat stat, boolean onLeave, boolean exempt, boolean holder) {
        public boolean isProblem() { return onLeave || member == null; }
    }

    /** A holder of a fixed duty; away = why not on it that day (on leave, exempt, ...), or null. */
    public record HolderRow(DutyHolder holder, Member member, String away, long days) { }

    /** One duty of the day: what it needs and who is on it. */
    public record DutyGroup(Row duty, ReqRow req, List<Slot> slots) {
        public int getNeeded() { return req.getTotal(); }
        public int getMissing() { return Math.max(0, req.getTotal() - slots.size()); }
    }

    /**
     * A member who can do a duty, with the last 30 days and what stops them that day (on leave, another duty, exempt).
     * holds = the fixed duty the member keeps, or null.
     */
    public record Fair(Member member, Stat stat, int present, String today, boolean onLeave, boolean exempt, boolean excused, String holds) {
        public boolean isFree() { return today == null && !onLeave && !exempt && !excused && holds == null; }
    }

    public record Day(LocalDate date, List<DutyGroup> groups, int allotted, int needed) { }

    /** One duty's page: its requirement, its holders (fixed duty), who is on it that day and every member who can do it (fairest first). */
    public record DutyPage(LocalDate date, Row duty, ReqRow req, List<HolderRow> holders, List<Slot> slots, List<Fair> eligible) {
        public int getFreeCount() { return (int) eligible.stream().filter(Fair::isFree).count(); }
    }

    public record AllotResult(int added, int removed, List<String> shortages) { }

    /** One member on the summary page: the WINDOW days up to the date, days present in them, and their state that day. */
    public record SummaryRow(Member member, Stat stat, int present, boolean onLeave, boolean exempt) { }

    /** A day of a member on the summary page that has a duty or leave (leave = the leave type, or null). */
    public record SummaryDay(Long id, String date, String key, String duty, int points, String by, String leave) { }

    /** What the day's allotment and leave give the parade state ("row|col" -> number; held per column). */
    public record ParadeFill(Map<String, Integer> duty, Map<String, Integer> absent, Map<String, Integer> held,
                             int allotted, int onLeave, List<String> unmapped) { }

    // ------------------------------------------------------------------ duties and requirements

    /** The parade state's duty rows (the duties that can be allotted), with the duties added on this page. */
    public static List<Row> duties() {
        return ParadeLayout.rows().stream().filter(r -> r.section() == Section.DUTY && r.isInput()).toList();
    }

    public static String dutyLabel(String key) {
        return ParadeLayout.label(key);
    }

    private static boolean isDuty(String key) {
        return duties().stream().anyMatch(r -> r.key().equals(key));
    }

    @Transactional(readOnly = true)
    public boolean hasRequirements() {
        return requirements.count() > 0;
    }

    /** Every duty with what is set for it (also the ones that need nobody), in parade state order. */
    @Transactional(readOnly = true)
    public List<ReqRow> requirementRows() {
        Map<String, List<DutyRequirement>> byDuty = requirements.findAll().stream()
                .collect(Collectors.groupingBy(DutyRequirement::getDutyKey));
        List<ReqRow> out = new ArrayList<>();
        for (Row duty : duties()) out.add(reqRow(duty, byDuty.getOrDefault(duty.key(), List.of())));
        return out;
    }

    private static ReqRow reqRow(Row duty, List<DutyRequirement> list) {
        Map<String, Integer> needed = new LinkedHashMap<>();
        for (String[] c : ManpowerService.COLUMNS) needed.put(c[0], 0);
        String coy = null, trade = null;
        int points = 1;
        boolean fixed = false;
        for (DutyRequirement r : list) {
            needed.put(r.getRankKey(), r.getNeeded());
            coy = r.getCoy();
            trade = r.getTrade();
            points = r.getPoints();
            fixed = r.isFixed();
        }
        return new ReqRow(duty, needed, coy, trade, points, fixed);
    }

    /**
     * Saves one duty's requirement from its form: "n.<rank>" = needed, "coy", "trade", "pts", "fixed". Replaces what
     * the duty had; holders it no longer has room for are released (the newest first). Returns an error or null.
     */
    @Transactional
    public String saveRequirement(String dutyKey, Map<String, String> form) {
        if (dutyKey == null || !isDuty(dutyKey)) return "Unknown duty.";
        String coy = clean(form.get("coy"));
        if (coy != null && ManpowerService.COYS.stream().noneMatch(c -> c[0].equals(coy))) return "Unknown coy.";
        String trade = trades(form.get("trade")).isEmpty() ? null : String.join(", ", trades(form.get("trade")));
        if (trade != null && trade.length() > 100) return "The trades can be at most 100 characters.";
        int points;
        String rawPoints = clean(form.get("pts"));
        try {
            points = rawPoints == null ? 1 : Integer.parseInt(rawPoints);
        } catch (NumberFormatException e) {
            return "Points must be a whole number.";
        }
        if (points < 1 || points > MAX_POINTS) return "Points must be between 1 and " + MAX_POINTS + ".";
        boolean fixed = form.get("fixed") != null;
        List<DutyRequirement> list = new ArrayList<>();
        for (String[] c : ManpowerService.COLUMNS) {
            String raw = clean(form.get("n." + c[0]));
            if (raw == null) continue;
            int n;
            try {
                n = Integer.parseInt(raw);
            } catch (NumberFormatException e) {
                return "\"" + raw + "\" is not a whole number (" + c[1] + ").";
            }
            if (n < 0 || n > MAX_NEEDED) return "A duty can need 0 to " + MAX_NEEDED + " of a rank (" + c[1] + ").";
            if (n == 0) continue;
            DutyRequirement r = new DutyRequirement();
            r.setDutyKey(dutyKey);
            r.setRankKey(c[0]);
            r.setNeeded(n);
            r.setCoy(coy);
            r.setTrade(trade);
            r.setPoints(points);
            r.setFixed(fixed);
            list.add(r);
        }
        requirements.deleteAll(requirements.findAll().stream().filter(r -> r.getDutyKey().equals(dutyKey)).toList());
        requirements.flush();
        requirements.saveAll(list);
        // holders beyond the places now needed of their rank (or of a duty no longer fixed) are released, newest first
        Map<String, Integer> room = new HashMap<>();
        if (fixed) list.forEach(r -> room.put(r.getRankKey(), r.getNeeded()));
        List<DutyHolder> held = holders.findByDutyKeyOrderBySinceAscIdAsc(dutyKey);
        Map<String, Integer> kept = new HashMap<>();
        for (DutyHolder h : held) {
            if (kept.merge(h.getRankKey(), 1, Integer::sum) > room.getOrDefault(h.getRankKey(), 0)) holders.delete(h);
        }
        return null;
    }

    /** "dvr, Opr" -> [DVR, OPR]. */
    private static List<String> trades(String raw) {
        if (raw == null) return List.of();
        return Arrays.stream(raw.split("[,;/]")).map(t -> t.trim().toUpperCase(Locale.ROOT)).filter(t -> !t.isEmpty()).distinct().toList();
    }

    // ------------------------------------------------------------------ the day

    /** Every duty of the day: what it needs and who is on it. */
    @Transactional(readOnly = true)
    public Day day(LocalDate date) {
        Context ctx = context(date);
        List<DutyAssignment> today = assignments.findByDutyDate(date);
        Map<String, List<DutyAssignment>> byDuty = today.stream().collect(Collectors.groupingBy(DutyAssignment::getDutyKey));
        List<DutyGroup> groups = new ArrayList<>();
        int needed = 0;
        for (ReqRow req : requirementRows()) {
            groups.add(new DutyGroup(req.duty(), req, slots(ctx, byDuty.getOrDefault(req.duty().key(), List.of()))));
            needed += req.getTotal();
        }
        return new Day(date, groups, today.size(), needed);
    }

    /** One duty of the day with every member who can do it: free members first, fairest first. */
    @Transactional(readOnly = true)
    public Optional<DutyPage> dutyPage(LocalDate date, String dutyKey) {
        if (dutyKey == null || !isDuty(dutyKey)) return Optional.empty();
        Context ctx = context(date);
        Row duty = duties().stream().filter(r -> r.key().equals(dutyKey)).findFirst().orElseThrow();
        ReqRow req = reqRow(duty, requirements.findAll().stream().filter(r -> r.getDutyKey().equals(dutyKey)).toList());
        List<DutyAssignment> today = assignments.findByDutyDate(date);
        Map<Long, DutyAssignment> byUser = new HashMap<>();
        today.forEach(a -> byUser.put(a.getUserId(), a));
        List<Fair> eligible = new ArrayList<>();
        Comparator<Member> fairness = ctx.fairness(date, dutyKey);
        for (Member m : ctx.members.values()) {
            if (m.column() == null || req.needed().getOrDefault(m.column(), 0) == 0) continue;
            if (!ctx.matches(m, req.coy(), req.trade())) continue;
            DutyAssignment a = byUser.get(m.userId());
            boolean here = a != null && a.getDutyKey().equals(dutyKey);
            if (here) continue; // already in the list of who is on it
            DutyHolder h = ctx.holders.get(m.userId());
            eligible.add(new Fair(m, ctx.stat(m.userId()), ctx.present(m.userId()), a == null ? null : dutyLabel(a.getDutyKey()),
                    ctx.onLeave.containsKey(m.userId()), ctx.exempt.contains(m.userId()), ctx.excused.contains(m.userId()),
                    h == null ? null : dutyLabel(h.getDutyKey())));
        }
        eligible.sort(Comparator.comparing((Fair f) -> !f.isFree()).thenComparing(Fair::member, fairness));
        List<DutyAssignment> mine = today.stream().filter(a -> a.getDutyKey().equals(dutyKey)).toList();
        List<HolderRow> held = new ArrayList<>();
        for (DutyHolder h : ctx.holders.values()) {
            if (!h.getDutyKey().equals(dutyKey)) continue;
            Member m = ctx.members.get(h.getUserId());
            String away = m == null ? "Not in the unit any more"
                    : ctx.onLeave.containsKey(h.getUserId()) ? "On leave"
                    : ctx.exempt.contains(h.getUserId()) ? "Exempt"
                    : ctx.excused.contains(h.getUserId()) ? "Kept off today"
                    : byUser.containsKey(h.getUserId()) && !byUser.get(h.getUserId()).getDutyKey().equals(dutyKey)
                    ? "On " + dutyLabel(byUser.get(h.getUserId()).getDutyKey()) : null;
            held.add(new HolderRow(h, m, away, Math.max(0, date.toEpochDay() - h.getSince().toEpochDay() + 1)));
        }
        held.sort(Comparator.comparing((HolderRow r) -> r.holder().getSince()).thenComparing(r -> r.holder().getId()));
        return Optional.of(new DutyPage(date, duty, req, held, slots(ctx, mine), eligible));
    }

    private static List<Slot> slots(Context ctx, List<DutyAssignment> list) {
        return list.stream()
                .map(a -> new Slot(a, ctx.members.get(a.getUserId()), ctx.stat(a.getUserId()),
                        ctx.onLeave.containsKey(a.getUserId()), ctx.exempt.contains(a.getUserId()), ctx.holds(a.getUserId(), a.getDutyKey())))
                .sorted(Comparator.comparingInt((Slot s) -> s.member() == null ? 999 : s.member().rankOrder())
                        .thenComparing(s -> s.member() == null ? "" : s.member().name(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LocalDate> recentDates() {
        return assignments.recentDates(PageRequest.of(0, 30));
    }

    /** A member's duties in the WINDOW days up to the date (newest first). */
    @Transactional(readOnly = true)
    public List<DutyAssignment> history(Long userId, LocalDate upTo) {
        return assignments.findByUserIdAndDutyDateBetweenOrderByDutyDateDesc(userId, upTo.minusDays(WINDOW - 1L), upTo);
    }

    /**
     * Every member with their duties in the WINDOW days up to the date (the same days as the member page, the date
     * included), in Manpower State order. days gets, per member, the days with a duty or leave.
     */
    @Transactional(readOnly = true)
    public List<SummaryRow> summary(LocalDate upTo, Map<Long, List<SummaryDay>> days) {
        LocalDate from = upTo.minusDays(WINDOW - 1L);
        Map<Long, Stat> stats = new HashMap<>();
        for (DutyAssignment a : assignments.findByDutyDateBetween(from, upTo)) {
            days.computeIfAbsent(a.getUserId(), k -> new ArrayList<>()).add(new SummaryDay(a.getId(), a.getDutyDate().toString(),
                    a.getDutyKey(), dutyLabel(a.getDutyKey()), a.getPoints(), a.isAuto() ? "Automatic" : a.getCreatedByName(), null));
            Stat s = stats.getOrDefault(a.getUserId(), Stat.NONE);
            boolean newer = s.last() == null || a.getDutyDate().isAfter(s.last());
            String label = dutyLabel(a.getDutyKey());
            Map<String, Integer> byDuty = new LinkedHashMap<>(s.byDuty());
            byDuty.merge(label, 1, Integer::sum);
            stats.put(a.getUserId(), new Stat(s.count() + 1, s.points() + a.getPoints(),
                    newer ? a.getDutyDate() : s.last(), newer ? label : s.lastDuty(), byDuty));
        }
        Map<Long, Integer> leaveDays = new HashMap<>();
        for (LeaveApplication l : leaves.findByStatusAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByFromDateAsc(
                LeaveApplication.Status.APPROVED, upTo, from)) {
            LocalDate a = l.getFromDate().isBefore(from) ? from : l.getFromDate();
            LocalDate b = l.getToDate().isAfter(upTo) ? upTo : l.getToDate();
            leaveDays.merge(l.getUserId(), (int) (b.toEpochDay() - a.toEpochDay() + 1), Integer::sum);
            for (LocalDate d = a; !d.isAfter(b); d = d.plusDays(1)) {
                days.computeIfAbsent(l.getUserId(), k -> new ArrayList<>())
                        .add(new SummaryDay(null, d.toString(), null, null, 0, null, l.getLeaveType() == null ? "Leave" : l.getLeaveType().getLabel()));
            }
        }
        Set<Long> onLeave = new HashSet<>();
        leaveService.onLeave(upTo).forEach(l -> onLeave.add(l.getUserId()));
        Set<Long> exempt = new HashSet<>();
        infos.findAll().forEach(i -> { if (i.isDutyExempt()) exempt.add(i.getUserId()); });
        List<SummaryRow> out = new ArrayList<>();
        for (Member m : allMembers()) {
            int present = Math.max(0, WINDOW - Math.min(WINDOW, leaveDays.getOrDefault(m.userId(), 0)));
            out.add(new SummaryRow(m, stats.getOrDefault(m.userId(), Stat.NONE), present,
                    onLeave.contains(m.userId()), exempt.contains(m.userId())));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public Optional<Member> member(Long userId) {
        return allMembers().stream().filter(m -> m.userId().equals(userId)).findFirst();
    }

    // ------------------------------------------------------------------ automatic allotment

    /**
     * Allots the date. redo = false: keeps the allotment, takes off members now on leave or exempt (or no longer in
     * the unit) and fills the empty places. redo = true: starts again from nobody. dutyKey = only that duty
     * (null = every duty).
     */
    @Transactional
    public AllotResult autoAllot(LocalDate date, boolean redo, String byName) {
        return autoAllot(date, redo, byName, null);
    }

    @Transactional
    public AllotResult autoAllot(LocalDate date, boolean redo, String byName, String dutyKey) {
        Context ctx = context(date);
        List<DutyAssignment> today = new ArrayList<>(assignments.findByDutyDate(date));
        List<DutyRequirement> reqs = new ArrayList<>(requirements.findAll());
        reqs.removeIf(r -> !isDuty(r.getDutyKey()) || (dutyKey != null && !dutyKey.equals(r.getDutyKey())));
        int removed = 0;
        if (redo) {
            for (Iterator<DutyAssignment> it = today.iterator(); it.hasNext(); ) {
                DutyAssignment a = it.next();
                if (dutyKey != null && !dutyKey.equals(a.getDutyKey())) continue;
                assignments.delete(a);
                it.remove();
                removed++;
            }
            assignments.flush();
        } else {
            for (Iterator<DutyAssignment> it = today.iterator(); it.hasNext(); ) {
                DutyAssignment a = it.next();
                if (dutyKey != null && !dutyKey.equals(a.getDutyKey())) continue;
                // an exempt member put on by hand stays: that was chosen on purpose
                boolean exemptAuto = a.isAuto() && ctx.exempt.contains(a.getUserId());
                if (ctx.onLeave.containsKey(a.getUserId()) || exemptAuto || !ctx.members.containsKey(a.getUserId())) {
                    assignments.delete(a);
                    it.remove();
                    removed++;
                }
            }
            removed += trimExcess(ctx, today, reqs);
        }
        LocalDateTime now = LocalDateTime.now();
        int[] fixedResult = holdersFirst(ctx, date, today, reqs, byName, now);
        removed += fixedResult[1];
        Set<Long> busy = today.stream().map(DutyAssignment::getUserId).collect(Collectors.toCollection(HashSet::new));
        Map<String, Integer> filled = new HashMap<>();
        for (DutyAssignment a : today) filled.merge(a.getDutyKey() + "|" + a.getRankKey(), 1, Integer::sum);

        // scarce places first: the requirement with the fewest members to choose from per place needed
        List<String> order = ParadeLayout.rows().stream().map(Row::key).toList();
        reqs.sort(Comparator.comparingDouble((DutyRequirement r) -> (double) ctx.pool(r, busy).size() / Math.max(1, r.getNeeded()))
                .thenComparingInt(r -> order.indexOf(r.getDutyKey())));

        int added = fixedResult[0];
        List<String> shortages = new ArrayList<>();
        for (DutyRequirement r : reqs) {
            int missing = r.getNeeded() - filled.getOrDefault(r.getDutyKey() + "|" + r.getRankKey(), 0);
            if (missing <= 0) continue;
            List<Member> pool = ctx.pool(r, busy);
            pool.sort(ctx.fairness(date, r.getDutyKey()));
            int take = Math.min(missing, pool.size());
            for (int i = 0; i < take; i++) {
                Member m = pool.get(i);
                assignments.save(assignment(date, m, r.getDutyKey(), r.getPoints(), true, byName, now));
                busy.add(m.userId());
                added++;
            }
            if (take < missing) {
                shortages.add(dutyLabel(r.getDutyKey()) + ": " + (missing - take) + " " + r.getRankKey()
                        + (r.getCoy() == null ? "" : " (" + r.getCoy() + ")") + " short");
            }
        }
        return new AllotResult(added, removed, shortages);
    }

    /**
     * Fixed duties, before the fair picks: holders who left the unit or changed rank are released, missing holders
     * are picked (who is on the duty that day first, then the fairest free member), and every holder who can do the
     * duty that day is put on it, in place of an automatic replacement or off an automatic other duty. A holder
     * away (leave, exempt, kept off) is covered by the fair pick that follows, for that day only. Returns {added, removed}.
     */
    private int[] holdersFirst(Context ctx, LocalDate date, List<DutyAssignment> today, List<DutyRequirement> reqs,
                               String byName, LocalDateTime now) {
        int added = 0, removed = 0;
        for (DutyRequirement r : reqs) {
            if (!r.isFixed() || r.getNeeded() <= 0) continue;
            List<DutyHolder> mine = new ArrayList<>();
            for (DutyHolder h : new ArrayList<>(ctx.holders.values())) {
                if (!h.getDutyKey().equals(r.getDutyKey()) || !h.getRankKey().equals(r.getRankKey())) continue;
                Member m = ctx.members.get(h.getUserId());
                if (m == null || !r.getRankKey().equals(m.column())) {
                    holders.delete(h);
                    ctx.holders.remove(h.getUserId());
                } else {
                    mine.add(h);
                }
            }
            if (mine.size() < r.getNeeded()) {
                List<Member> picks = new ArrayList<>();
                for (DutyAssignment a : today) {
                    Member m = ctx.members.get(a.getUserId());
                    if (a.getDutyKey().equals(r.getDutyKey()) && a.getRankKey().equals(r.getRankKey()) && m != null
                            && r.getRankKey().equals(m.column()) && !ctx.holders.containsKey(a.getUserId())) picks.add(m);
                }
                picks.sort(ctx.fairness(date, r.getDutyKey()));
                Set<Long> busy = today.stream().map(DutyAssignment::getUserId).collect(Collectors.toSet());
                List<Member> pool = ctx.pool(r, busy);
                pool.sort(ctx.fairness(date, r.getDutyKey()));
                picks.addAll(pool);
                for (Member m : picks.subList(0, Math.min(r.getNeeded() - mine.size(), picks.size()))) {
                    DutyHolder h = new DutyHolder();
                    h.setDutyKey(r.getDutyKey());
                    h.setRankKey(r.getRankKey());
                    h.setUserId(m.userId());
                    h.setSince(date);
                    h.setAuto(true);
                    h.setCreatedByName(byName);
                    h.setCreatedAt(now);
                    holders.save(h);
                    ctx.holders.put(m.userId(), h);
                    mine.add(h);
                }
            }
            for (DutyHolder h : mine) {
                Long u = h.getUserId();
                if (ctx.onLeave.containsKey(u) || ctx.exempt.contains(u) || ctx.excused.contains(u)) continue;
                DutyAssignment current = today.stream().filter(a -> a.getUserId().equals(u)).findFirst().orElse(null);
                if (current != null && current.getDutyKey().equals(r.getDutyKey())) continue;
                if (current != null && !current.isAuto()) continue; // put on another duty by hand: covered today
                // on another duty that is not being allotted now (one duty only): its place would stay empty
                if (current != null && reqs.stream().noneMatch(x -> x.getDutyKey().equals(current.getDutyKey()))) continue;
                List<DutyAssignment> same = today.stream()
                        .filter(a -> a.getDutyKey().equals(r.getDutyKey()) && a.getRankKey().equals(r.getRankKey())).toList();
                DutyAssignment replacement = null;
                if (same.size() >= r.getNeeded()) {
                    replacement = same.stream().filter(a -> a.isAuto() && !ctx.holds(a.getUserId(), r.getDutyKey())).findFirst().orElse(null);
                    if (replacement == null) continue; // the places are taken by hand
                }
                for (DutyAssignment off : new DutyAssignment[]{current, replacement}) {
                    if (off == null) continue;
                    assignments.delete(off);
                    today.remove(off);
                    removed++;
                }
                assignments.flush();
                DutyAssignment a = assignments.save(assignment(date, ctx.members.get(u), r.getDutyKey(), r.getPoints(), true, byName, now));
                today.add(a);
                added++;
            }
        }
        return new int[]{added, removed};
    }

    /**
     * Makes the member a holder of the fixed duty from the date on (until released), and allots today and tomorrow
     * again so they go on it. Returns an error or null.
     */
    @Transactional
    public String fix(LocalDate date, String dutyKey, Long userId, String byName) {
        if (date == null) return "Select the date.";
        if (dutyKey == null || !isDuty(dutyKey)) return "Select the duty.";
        Member m = allMembers().stream().filter(x -> x.userId().equals(userId)).findFirst().orElse(null);
        if (m == null || m.column() == null) return "Select a member.";
        DutyRequirement r = requirements.findAll().stream()
                .filter(x -> x.getDutyKey().equals(dutyKey) && x.getRankKey().equals(m.column())).findFirst().orElse(null);
        if (r == null || !r.isFixed()) return dutyLabel(dutyKey) + " is not a fixed duty for " + m.column() + ".";
        DutyHolder own = holders.findAll().stream().filter(h -> h.getUserId().equals(userId)).findFirst().orElse(null);
        if (own != null) {
            return own.getDutyKey().equals(dutyKey) ? m.rank() + " " + m.name() + " already keeps this duty."
                    : m.rank() + " " + m.name() + " keeps " + dutyLabel(own.getDutyKey()) + ": release them there first.";
        }
        long held = holders.findByDutyKeyOrderBySinceAscIdAsc(dutyKey).stream().filter(h -> h.getRankKey().equals(m.column())).count();
        if (held >= r.getNeeded()) {
            return "All " + r.getNeeded() + " " + m.column() + " places of this duty are kept: release one first.";
        }
        DutyHolder h = new DutyHolder();
        h.setDutyKey(dutyKey);
        h.setRankKey(m.column());
        h.setUserId(userId);
        h.setSince(date);
        h.setAuto(false);
        h.setCreatedByName(byName);
        h.setCreatedAt(LocalDateTime.now());
        holders.save(h);
        holders.flush();
        excuses.deleteFor(date, userId); // chosen by hand: no longer kept off that day
        refresh(date, byName);
        return null;
    }

    /**
     * Releases a holder of a fixed duty: from the date on (not before today) they are taken off the duty where the
     * automatic allotment put them. The place stays empty until a new holder is made or the duty is allotted.
     * Returns the duty key, or null when the holder is gone.
     */
    @Transactional
    public String release(Long holderId, LocalDate date) {
        DutyHolder h = holders.findById(holderId).orElse(null);
        if (h == null) return null;
        LocalDate from = date == null || date.isBefore(LocalDate.now()) ? LocalDate.now() : date;
        for (DutyAssignment a : assignments.findByUserIdAndDutyDateBetweenOrderByDutyDateDesc(h.getUserId(), from, from.plusYears(1))) {
            if (a.isAuto() && a.getDutyKey().equals(h.getDutyKey())) assignments.delete(a);
        }
        holders.delete(h);
        return h.getDutyKey();
    }

    /** Allots today and tomorrow again (what is allotted stays), where they are not before the date. */
    private void refresh(LocalDate from, String byName) {
        LocalDate today = LocalDate.now();
        for (LocalDate d : new LocalDate[]{today, today.plusDays(1)}) {
            if (!d.isBefore(from)) autoAllot(d, false, byName, null);
        }
    }

    /**
     * Takes off automatic members beyond what a duty with a requirement needs of their rank now (after the
     * requirement was lowered): the ones with the most duty go first, holders of a fixed duty last. Members put on by hand stay.
     */
    private int trimExcess(Context ctx, List<DutyAssignment> today, List<DutyRequirement> reqs) {
        Set<String> withReq = reqs.stream().map(DutyRequirement::getDutyKey).collect(Collectors.toSet());
        Map<String, Integer> needed = new HashMap<>();
        reqs.forEach(r -> needed.put(r.getDutyKey() + "|" + r.getRankKey(), r.getNeeded()));
        Map<String, List<DutyAssignment>> groups = today.stream().filter(a -> withReq.contains(a.getDutyKey()))
                .collect(Collectors.groupingBy(a -> a.getDutyKey() + "|" + a.getRankKey()));
        int removed = 0;
        for (Map.Entry<String, List<DutyAssignment>> g : groups.entrySet()) {
            int excess = g.getValue().size() - needed.getOrDefault(g.getKey(), 0);
            if (excess <= 0) continue;
            List<DutyAssignment> autos = new ArrayList<>(g.getValue().stream().filter(DutyAssignment::isAuto).toList());
            // holders of the duty go last; of the others, the most duty first
            autos.sort(Comparator.comparing((DutyAssignment a) -> ctx.holds(a.getUserId(), a.getDutyKey()))
                    .thenComparing(Comparator.comparingDouble((DutyAssignment a) -> ctx.rate(a.getUserId())).reversed()));
            for (DutyAssignment a : autos.subList(0, Math.min(excess, autos.size()))) {
                assignments.delete(a);
                today.remove(a);
                removed++;
            }
        }
        return removed;
    }

    /** Takes the member off the duty and puts the next fair member of the same rank on it; userId = that member instead. */
    @Transactional
    public String replace(Long assignmentId, Long userId, String byName) {
        DutyAssignment a = assignments.findById(assignmentId).orElse(null);
        if (a == null) return "That duty is no longer allotted.";
        Context ctx = context(a.getDutyDate());
        Member next;
        if (userId != null) {
            next = ctx.members.get(userId);
            if (next == null) return "Member not found.";
            String error = ctx.canTake(next, a.getDutyDate(), assignments.findByDutyDate(a.getDutyDate()), a.getId());
            if (error != null) return error;
        } else {
            DutyRequirement r = requirementFor(a.getDutyKey(), a.getRankKey());
            Set<Long> busy = assignments.findByDutyDate(a.getDutyDate()).stream().map(DutyAssignment::getUserId).collect(Collectors.toSet());
            List<Member> pool = ctx.pool(r, busy);
            if (pool.isEmpty()) return "No other " + a.getRankKey() + " is free for " + dutyLabel(a.getDutyKey()) + ".";
            pool.sort(ctx.fairness(a.getDutyDate(), a.getDutyKey()));
            next = pool.get(0);
        }
        excuse(a.getDutyDate(), a.getUserId(), byName);
        a.setUserId(next.userId());
        a.setRankKey(next.column());
        a.setAuto(userId == null);
        a.setCreatedByName(byName);
        a.setCreatedAt(LocalDateTime.now());
        assignments.save(a);
        return null;
    }

    /** Puts a member on a duty by hand. Returns an error or null. */
    @Transactional
    public String assign(LocalDate date, String dutyKey, Long userId, String byName) {
        if (date == null) return "Select the date.";
        if (dutyKey == null || !isDuty(dutyKey)) return "Select the duty.";
        Context ctx = context(date);
        Member m = ctx.members.get(userId);
        if (m == null || m.column() == null) return "Select a member.";
        String error = ctx.canTake(m, date, assignments.findByDutyDate(date), null);
        if (error != null) return error;
        DutyRequirement r = requirementFor(dutyKey, m.column());
        excuses.deleteFor(date, userId); // chosen by hand: no longer kept off that day
        assignments.save(assignment(date, m, dutyKey, r.getPoints(), false, byName, LocalDateTime.now()));
        return null;
    }

    /**
     * Sets a member's duty on a day from the summary page: dutyKey = the duty (changes the day's duty, or adds one),
     * empty = no duty that day (removed and not allotted again that day). Returns an error or null.
     */
    @Transactional
    public String setDay(Long userId, LocalDate date, String dutyKey, String byName) {
        if (date == null) return "Select the date.";
        DutyAssignment current = assignments.findByDutyDate(date).stream()
                .filter(a -> a.getUserId().equals(userId)).findFirst().orElse(null);
        if (dutyKey == null || dutyKey.isBlank()) {
            if (current == null) return "No duty on that day.";
            remove(current.getId(), byName);
            return null;
        }
        if (!isDuty(dutyKey)) return "Select the duty.";
        if (current == null) return assign(date, dutyKey, userId, byName);
        if (current.getDutyKey().equals(dutyKey)) return null;
        current.setDutyKey(dutyKey);
        current.setPoints(requirementFor(dutyKey, current.getRankKey()).getPoints());
        current.setAuto(false); // changed by hand: the automatic allotment leaves it alone
        current.setCreatedByName(byName);
        current.setCreatedAt(LocalDateTime.now());
        assignments.save(current);
        return null;
    }

    /** Takes the member off the duty; the automatic allotment leaves them off every duty that day. */
    @Transactional
    public void remove(Long assignmentId, String byName) {
        assignments.findById(assignmentId).ifPresent(a -> {
            excuse(a.getDutyDate(), a.getUserId(), byName);
            assignments.delete(a);
        });
    }

    /** Removes the day's allotment and who was kept off it, so the day can be allotted from the start. */
    @Transactional
    public void clear(LocalDate date) {
        assignments.deleteByDate(date);
        excuses.deleteByDate(date);
    }

    private void excuse(LocalDate date, Long userId, String byName) {
        if (excuses.existsByExcuseDateAndUserId(date, userId)) return;
        DutyExcuse e = new DutyExcuse();
        e.setExcuseDate(date);
        e.setUserId(userId);
        e.setCreatedByName(byName);
        e.setCreatedAt(LocalDateTime.now());
        excuses.save(e);
    }

    /** Sets whether the member is left out of the automatic allotment. */
    @Transactional
    public void setExempt(Long userId, boolean exempt) {
        MemberInfo mi = infos.findById(userId).orElseGet(MemberInfo::new);
        mi.setUserId(userId);
        mi.setDutyExempt(exempt);
        mi.setUpdatedAt(LocalDateTime.now());
        infos.save(mi);
    }

    // ------------------------------------------------------------------ parade state

    /**
     * The parade state numbers from the day's allotment (duty rows) and approved leave (leave rows), and the held
     * strength per column from the Manpower State. A member on leave is counted on leave only. Members whose coy is
     * not set, or whose coy has no column for the rank, are listed in unmapped.
     */
    @Transactional(readOnly = true)
    public ParadeFill paradeFill(LocalDate date) {
        Map<Long, Member> members = new HashMap<>();
        allMembers().forEach(m -> members.put(m.userId(), m));
        Map<String, Integer> held = new HashMap<>(), duty = new HashMap<>(), absent = new HashMap<>();
        Set<String> unmapped = new TreeSet<>();
        for (Member m : members.values()) {
            String col = paradeColumn(m);
            if (col == null) {
                if (m.category() != ums.module.task.UnitTask.Category.OTHER) unmapped.add(label(m));
                continue;
            }
            held.merge(col, 1, Integer::sum);
        }
        Map<Long, LeaveApplication> onLeave = new HashMap<>();
        for (LeaveApplication l : leaveService.onLeave(date)) onLeave.putIfAbsent(l.getUserId(), l);
        int leaveCount = 0;
        for (LeaveApplication l : onLeave.values()) {
            Member m = members.get(l.getUserId());
            String col = m == null ? null : paradeColumn(m);
            if (col == null) continue;
            absent.merge(LEAVE_ROWS.getOrDefault(l.getLeaveType(), "a_other") + "|" + col, 1, Integer::sum);
            leaveCount++;
        }
        int allotted = 0;
        for (DutyAssignment a : assignments.findByDutyDate(date)) {
            if (onLeave.containsKey(a.getUserId())) continue;
            Member m = members.get(a.getUserId());
            String col = m == null ? null : paradeColumn(m);
            if (col == null) continue;
            duty.merge(a.getDutyKey() + "|" + col, 1, Integer::sum);
            allotted++;
        }
        return new ParadeFill(duty, absent, held, allotted, leaveCount, new ArrayList<>(unmapped));
    }

    /**
     * Who paradeFill counts in each duty and leave cell of the parade state, and in প্যারেডে হাজির everyone else of
     * the column: "row|col" -> "rank name (army no)", in rank order. A member on leave is listed on leave only.
     */
    @Transactional(readOnly = true)
    public Map<String, List<String>> paradeNames(LocalDate date) {
        Map<Long, Member> members = new HashMap<>();
        allMembers().forEach(m -> members.put(m.userId(), m));
        Map<String, List<Member>> cells = new HashMap<>();
        Map<Long, LeaveApplication> onLeave = new HashMap<>();
        for (LeaveApplication l : leaveService.onLeave(date)) onLeave.putIfAbsent(l.getUserId(), l);
        for (LeaveApplication l : onLeave.values()) {
            Member m = members.get(l.getUserId());
            String col = m == null ? null : paradeColumn(m);
            if (col != null) cells.computeIfAbsent(LEAVE_ROWS.getOrDefault(l.getLeaveType(), "a_other") + "|" + col, k -> new ArrayList<>()).add(m);
        }
        Set<Long> onDuty = new HashSet<>();
        for (DutyAssignment a : assignments.findByDutyDate(date)) {
            if (onLeave.containsKey(a.getUserId())) continue;
            Member m = members.get(a.getUserId());
            String col = m == null ? null : paradeColumn(m);
            if (col == null) continue;
            cells.computeIfAbsent(a.getDutyKey() + "|" + col, k -> new ArrayList<>()).add(m);
            onDuty.add(m.userId());
        }
        // প্যারেডে হাজির: everyone else of the column (also those in the rows typed by hand: course, hospital, ...)
        for (Member m : members.values()) {
            String col = paradeColumn(m);
            if (col == null || onLeave.containsKey(m.userId()) || onDuty.contains(m.userId())) continue;
            cells.computeIfAbsent("parade|" + col, k -> new ArrayList<>()).add(m);
        }
        Map<String, List<String>> out = new HashMap<>();
        cells.forEach((k, list) -> out.put(k, list.stream()
                .sorted(Comparator.comparingInt(Member::rankOrder).thenComparing(Member::name, String.CASE_INSENSITIVE_ORDER))
                .map(DutyAllotService::label).toList()));
        return out;
    }

    /** The parade state absent rows that come from Leave Management. */
    public static Set<String> leaveRows() {
        return new HashSet<>(LEAVE_ROWS.values());
    }

    /** The member's parade state column ("op_or"), or null when the coy is not set or has no such column. */
    public static String paradeColumn(Member m) {
        String unit = COY_UNITS.get(m.coy());
        if (unit == null || m.column() == null) return null;
        String rank = switch (m.category()) {
            case OFFICER -> "off";
            case JCO -> "jco";
            case OR -> "or";
            case NC -> "NC(U)".equals(m.column()) ? "ncu" : "nce";
            default -> null;
        };
        if (rank == null) return null;
        String col = unit + "_" + rank;
        return ParadeLayout.isColumn(col) ? col : null;
    }

    // ------------------------------------------------------------------ helpers

    private List<Member> allMembers() {
        List<Member> out = new ArrayList<>();
        manpower.state().coys().forEach(g -> out.addAll(g.members()));
        return out;
    }

    private DutyRequirement requirementFor(String dutyKey, String rankKey) {
        return requirements.findAll().stream()
                .filter(r -> r.getDutyKey().equals(dutyKey) && r.getRankKey().equals(rankKey))
                .findFirst()
                .orElseGet(() -> {
                    DutyRequirement r = new DutyRequirement();
                    r.setDutyKey(dutyKey);
                    r.setRankKey(rankKey);
                    r.setPoints(requirements.findAll().stream().filter(x -> x.getDutyKey().equals(dutyKey))
                            .mapToInt(DutyRequirement::getPoints).findFirst().orElse(1));
                    return r;
                });
    }

    private static DutyAssignment assignment(LocalDate date, Member m, String dutyKey, int points, boolean auto, String byName, LocalDateTime now) {
        DutyAssignment a = new DutyAssignment();
        a.setDutyDate(date);
        a.setUserId(m.userId());
        a.setDutyKey(dutyKey);
        a.setRankKey(m.column());
        a.setPoints(points);
        a.setAuto(auto);
        a.setCreatedByName(byName);
        a.setCreatedAt(now);
        return a;
    }

    private static String label(Member m) {
        return m.rank() + " " + m.name() + " (" + m.armyNo() + ")";
    }

    private static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Members, leave, exemptions and the 30-day counts as they stand for one date. */
    private Context context(LocalDate date) {
        Context ctx = new Context();
        for (Member m : allMembers()) ctx.members.put(m.userId(), m);
        for (LeaveApplication l : leaveService.onLeave(date)) ctx.onLeave.putIfAbsent(l.getUserId(), l);
        infos.findAll().forEach(i -> { if (i.isDutyExempt()) ctx.exempt.add(i.getUserId()); });
        excuses.findByExcuseDate(date).forEach(e -> ctx.excused.add(e.getUserId()));
        Set<String> fixedDuties = requirements.findAll().stream().filter(DutyRequirement::isFixed)
                .map(DutyRequirement::getDutyKey).collect(Collectors.toSet());
        holders.findAll().forEach(h -> { if (fixedDuties.contains(h.getDutyKey())) ctx.holders.put(h.getUserId(), h); });
        assignments.findByDutyDate(date.plusDays(1)).forEach(a -> ctx.nextDay.add(a.getUserId()));
        // days on approved leave in the window: duty is counted per day present
        LocalDate from = date.minusDays(WINDOW), to = date.minusDays(1);
        Map<Long, Integer> leaveDays = new HashMap<>();
        for (LeaveApplication l : leaves.findByStatusAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByFromDateAsc(
                LeaveApplication.Status.APPROVED, to, from)) {
            LocalDate a = l.getFromDate().isBefore(from) ? from : l.getFromDate();
            LocalDate b = l.getToDate().isAfter(to) ? to : l.getToDate();
            leaveDays.merge(l.getUserId(), (int) (b.toEpochDay() - a.toEpochDay() + 1), Integer::sum);
        }
        leaveDays.forEach((u, d) -> ctx.present.put(u, Math.max(1, WINDOW - d)));
        for (DutyAssignment a : assignments.findByDutyDateBetween(date.minusDays(WINDOW), date.minusDays(1))) {
            Stat s = ctx.stats.getOrDefault(a.getUserId(), Stat.NONE);
            boolean newer = s.last() == null || a.getDutyDate().isAfter(s.last());
            String label = dutyLabel(a.getDutyKey());
            Map<String, Integer> byDuty = new LinkedHashMap<>(s.byDuty());
            byDuty.merge(label, 1, Integer::sum);
            ctx.stats.put(a.getUserId(), new Stat(s.count() + 1, s.points() + a.getPoints(),
                    newer ? a.getDutyDate() : s.last(), newer ? label : s.lastDuty(), byDuty));
        }
        return ctx;
    }

    private static final class Context {
        final Map<Long, Member> members = new LinkedHashMap<>();
        final Map<Long, LeaveApplication> onLeave = new HashMap<>();
        final Set<Long> exempt = new HashSet<>();
        final Map<Long, Stat> stats = new HashMap<>();
        /** Taken off a duty by hand that day. */
        final Set<Long> excused = new HashSet<>();
        /** On a duty the day after. */
        final Set<Long> nextDay = new HashSet<>();
        /** Days present in the window, for members who were on leave in it (the others: WINDOW). */
        final Map<Long, Integer> present = new HashMap<>();
        /** Holders of fixed duties, by member. */
        final Map<Long, DutyHolder> holders = new HashMap<>();

        /** The member keeps this (fixed) duty. */
        boolean holds(Long userId, String dutyKey) {
            DutyHolder h = holders.get(userId);
            return h != null && h.getDutyKey().equals(dutyKey);
        }

        Stat stat(Long userId) {
            return stats.getOrDefault(userId, Stat.NONE);
        }

        int present(Long userId) {
            return present.getOrDefault(userId, WINDOW);
        }

        /** Points per day present in the window. */
        double rate(Long userId) {
            return stat(userId).points() / (double) present(userId);
        }

        /**
         * Members who can fill the requirement: its rank (and coy), not on leave, not exempt, not busy that day, not
         * holding a fixed duty (they go on their own).
         */
        List<Member> pool(DutyRequirement r, Set<Long> busy) {
            List<Member> out = new ArrayList<>();
            for (Member m : members.values()) {
                if (!r.getRankKey().equals(m.column())) continue;
                if (!matches(m, r.getCoy(), r.getTrade())) continue;
                if (onLeave.containsKey(m.userId()) || exempt.contains(m.userId()) || excused.contains(m.userId()) || busy.contains(m.userId())) continue;
                if (holders.containsKey(m.userId())) continue;
                out.add(m);
            }
            return out;
        }

        /** The member is of the coy (null = any) and of one of the trades (null = any). */
        boolean matches(Member m, String coy, String trade) {
            if (coy != null && !coy.equals(m.coy())) return false;
            List<String> list = trades(trade);
            return list.isEmpty() || (m.trade() != null && list.contains(m.trade().toUpperCase(Locale.ROOT)));
        }

        /**
         * Fairest first: not on duty the day before or after, fewest points per day present in the 30 days, fewest
         * times on this duty, longest since the last duty, then an order that changes from day to day (so ties do
         * not always fall on the same member).
         */
        Comparator<Member> fairness(LocalDate date, String dutyKey) {
            LocalDate yesterday = date.minusDays(1);
            String label = dutyLabel(dutyKey);
            return Comparator.comparingInt((Member m) -> yesterday.equals(stat(m.userId()).last()) || nextDay.contains(m.userId()) ? 1 : 0)
                    .thenComparingDouble(m -> rate(m.userId()))
                    .thenComparingInt(m -> stat(m.userId()).byDuty().getOrDefault(label, 0))
                    .thenComparingInt(m -> stat(m.userId()).count())
                    .thenComparing(m -> stat(m.userId()).last(), Comparator.nullsFirst(Comparator.naturalOrder()))
                    .thenComparingInt(m -> Objects.hash(m.userId(), date.toEpochDay()));
        }

        /** Why the member cannot take a duty that day, or null. ignoreId = the assignment being changed. */
        String canTake(Member m, LocalDate date, List<DutyAssignment> today, Long ignoreId) {
            if (onLeave.containsKey(m.userId())) return m.rank() + " " + m.name() + " is on leave that day.";
            for (DutyAssignment a : today) {
                if (a.getUserId().equals(m.userId()) && !a.getId().equals(ignoreId)) {
                    return m.rank() + " " + m.name() + " already has a duty that day (" + dutyLabel(a.getDutyKey()) + ").";
                }
            }
            return null;
        }
    }
}
