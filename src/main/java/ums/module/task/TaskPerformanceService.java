package ums.module.task;

import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.dashboard.DashboardService;
import ums.master.Rank;
import ums.master.RankRepository;
import ums.module.performance.CourseResult;
import ums.module.performance.CourseResultRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.task.UnitTask.Status;

import java.time.LocalDate;
import java.util.*;

/**
 * Performance report on tasks given by officers and on course results: for each JCO / NCO / Snk / NC, the tasks given,
 * done and done on time, the courses done, and the overall rating, ranked best first. The overall rating is the average
 * of every assessment: each rated task (1-5 from the giver) and each course result (its points, entered by the Trg Clk).
 * Members are grouped by their current rank.
 * The report can count only tasks (Task Management's report), only courses, or both (Performance module).
 * Who sees what: the report and a member's record (for promotion boards) are officer level only; the top 5 by overall
 * rating are on the dashboard for everyone (top(5)); each member sees their own overall rating on their profile (overall),
 * never the rating of a single task.
 */
@Service
public class TaskPerformanceService {

    /** Report groups, from the rank: JCO = MWO / SWO / WO, NCO = Sgt / Cpl / Lcpl, Snk, NC = NC(E) / NC(U). */
    public enum Group {
        JCO("JCO"), NCO("NCO"), SNK("Snk"), NC("NC");
        private final String label;
        Group(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    /** What the rating counts: every assessment, only rated tasks, or only course results. */
    public enum Source {
        ALL("Overall"), TASK("By task"), COURSE("By course");
        private final String label;
        Source(String label) { this.label = label; }
        public String getLabel() { return label; }

        public static Source parse(String value) {
            if (value == null || value.isBlank()) return ALL;
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return ALL;
            }
        }
    }

    /**
     * One member's line in the report. rated = rated tasks, courses = course results; avgRating is the average of both
     * (null when there is none yet).
     */
    public record Row(Long userId, String username, String name, String rank, Group group, int rankOrder,
                      int given, int done, int active, int overdue, int onTime, int rated, int courses, Double avgRating) {
        /** Assessments in the overall rating: rated tasks and course results. */
        public int getAssessed() { return rated + courses; }
        /** Done on time, as a percent of the tasks done; null when none is done. */
        public Integer getOnTimePercent() { return done == 0 ? null : Math.round(onTime * 100f / done); }
        /** Average rating rounded to whole stars, for the star display. */
        public int getStars() { return avgRating == null ? 0 : (int) Math.round(avgRating); }
    }

    /** A member's page: their line in the report, every task and every course result (in the period), newest first. */
    public record MemberReport(Row row, List<UnitTask> tasks, List<CourseResult> courses) { }

    @Autowired
    private UnitTaskRepository tasks;
    @Autowired
    private AuthUserRepository users;
    @Autowired
    private RankRepository ranks;
    @Autowired
    private CourseResultRepository courseResults;
    @Autowired
    private DashboardService dashboardService;

    /** The rank's report group, or null for officers and members without a rank (left out of the report). */
    public static Group group(Rank rank) {
        if (rank == null || rank.getEnName() == null) return null;
        String en = rank.getEnName().toLowerCase(Locale.ROOT);
        if (en.contains("non-combatant")) return Group.NC;
        if (en.contains("warrant officer")) return Group.JCO;
        if (en.contains("sergeant") || en.contains("corporal")) return Group.NCO;
        if (en.contains("sainik") || en.contains("soldier")) return Group.SNK;
        return null;
    }

    /** Ranks in a group (or all report ranks), senior first: the rank filter. */
    @Transactional(readOnly = true)
    public List<Rank> ranks(Group group) {
        List<Rank> out = new ArrayList<>();
        for (Rank r : ranks.findAll()) {
            Group g = group(r);
            if (g != null && (group == null || g == group)) out.add(r);
        }
        out.sort(Comparator.comparingInt(TaskPerformanceService::rankOrder));
        return out;
    }

    /**
     * Members with at least one task or course result in the period (tasks given / courses ended from 'from' to 'to',
     * both optional), filtered by group and rank. Best first: highest overall rating, then more assessments, then more
     * tasks done; members not assessed yet last. Cancelled tasks are not counted.
     */
    @Transactional(readOnly = true)
    public List<Row> report(Group group, Long rankId, LocalDate from, LocalDate to) {
        return report(group, rankId, from, to, Source.ALL);
    }

    /** The report counting only the given source: tasks, courses or both. */
    @Transactional(readOnly = true)
    public List<Row> report(Group group, Long rankId, LocalDate from, LocalDate to, Source source) {
        Map<Long, Rank> rankById = rankMap();
        Map<Long, List<UnitTask>> byMember = new HashMap<>();
        if (source != Source.COURSE) {
            for (UnitTask t : tasks.findAll()) {
                if (t.getStatus() == Status.CANCELLED || !inPeriod(t, from, to)) continue;
                byMember.computeIfAbsent(t.getAssignedTo(), k -> new ArrayList<>()).add(t);
            }
        }
        Map<Long, List<CourseResult>> coursesByMember = new HashMap<>();
        if (source != Source.TASK) {
            for (CourseResult c : courseResults.findAll()) {
                if (!inPeriod(c.getCompletedOn(), from, to)) continue;
                coursesByMember.computeIfAbsent(c.getUserId(), k -> new ArrayList<>()).add(c);
            }
        }
        Set<Long> ids = new HashSet<>(byMember.keySet());
        ids.addAll(coursesByMember.keySet());
        List<Row> rows = new ArrayList<>();
        for (AuthUser u : users.findAllById(ids)) {
            Rank rank = rankById.get(u.getRankId());
            Group g = group(rank);
            if (g == null || (group != null && g != group) || (rankId != null && !rankId.equals(u.getRankId()))) continue;
            rows.add(row(u, rank, g, byMember.getOrDefault(u.getId(), List.of()), coursesByMember.getOrDefault(u.getId(), List.of())));
        }
        rows.sort(Comparator
                .comparing((Row r) -> r.avgRating() == null)
                .thenComparing((Row r) -> r.avgRating() == null ? 0 : -r.avgRating())
                .thenComparing(r -> -r.getAssessed())
                .thenComparing(r -> -r.done())
                .thenComparingInt(Row::rankOrder)
                .thenComparing(Row::name, String.CASE_INSENSITIVE_ORDER));
        return rows;
    }

    /** Assessments a member needs before they can appear in the top performers. */
    public static final int MIN_RATED_FOR_TOP = 3;

    /** The best rated members of all groups, all time; only members with at least MIN_RATED_FOR_TOP assessments. */
    @Transactional(readOnly = true)
    public List<Row> top(int n) {
        return top(n, null, null, null, null, Source.ALL);
    }

    /** The best rated members of the report as filtered; only members with at least MIN_RATED_FOR_TOP assessments. */
    @Transactional(readOnly = true)
    public List<Row> top(int n, Group group, Long rankId, LocalDate from, LocalDate to, Source source) {
        return report(group, rankId, from, to, source).stream()
                .filter(r -> r.avgRating() != null && r.getAssessed() >= MIN_RATED_FOR_TOP).limit(n).toList();
    }

    /**
     * Everyone with a rating from the source (all time), best first: the ranking pop-ups (top 5, then "view more").
     * Only members with at least minAssessed assessments are ranked.
     */
    @Transactional(readOnly = true)
    public List<Row> ranking(Source source, int minAssessed) {
        return report(null, null, null, null, source).stream()
                .filter(r -> r.avgRating() != null && r.getAssessed() >= minAssessed).toList();
    }

    /** Every member's all-time line by user id (assignee picker: ongoing tasks and overall rating). */
    @Transactional(readOnly = true)
    public Map<Long, Row> overallByUser() {
        Map<Long, Row> map = new HashMap<>();
        for (Row r : report(null, null, null, null)) map.put(r.userId(), r);
        return map;
    }

    /** A member's own overall line (all time) for their profile, or empty for officers and members without a rank. */
    @Transactional(readOnly = true)
    public Optional<Row> overall(Long userId) {
        return member(userId, null, null).map(MemberReport::row);
    }

    /** One member's record in the period, or empty for an unknown member or an officer. */
    @Transactional(readOnly = true)
    public Optional<MemberReport> member(Long userId, LocalDate from, LocalDate to) {
        return member(userId, from, to, Source.ALL);
    }

    /** One member's record counting only the given source (tasks, courses or both). */
    @Transactional(readOnly = true)
    public Optional<MemberReport> member(Long userId, LocalDate from, LocalDate to, Source source) {
        AuthUser u = users.findById(userId).orElse(null);
        if (u == null) return Optional.empty();
        Rank rank = u.getRankId() == null ? null : ranks.findById(u.getRankId()).orElse(null);
        Group g = group(rank);
        if (g == null) return Optional.empty();
        List<UnitTask> list = new ArrayList<>();
        if (source != Source.COURSE) {
            for (UnitTask t : tasks.findByAssignedToOrderByCreatedAtDesc(userId)) {
                if (t.getStatus() != Status.CANCELLED && inPeriod(t, from, to)) list.add(t);
            }
        }
        List<CourseResult> courses = new ArrayList<>();
        if (source != Source.TASK) {
            for (CourseResult c : courseResults.findByUserIdOrderByCompletedOnDescIdDesc(userId)) {
                if (inPeriod(c.getCompletedOn(), from, to)) courses.add(c);
            }
        }
        return Optional.of(new MemberReport(row(u, rank, g, list, courses), list, courses));
    }

    private Row row(AuthUser u, Rank rank, Group g, List<UnitTask> list, List<CourseResult> courses) {
        int done = 0, active = 0, overdue = 0, onTime = 0, rated = 0;
        double sum = 0;
        for (UnitTask t : list) {
            if (t.getStatus() == Status.DONE) {
                done++;
                if (Boolean.TRUE.equals(t.getOnTime())) onTime++;
            }
            if (t.isActive()) active++;
            if (t.isOverdue()) overdue++;
            if (t.getRating() != null) {
                rated++;
                sum += t.getRating();
            }
        }
        for (CourseResult c : courses) sum += c.getPoints();
        int assessed = rated + courses.size();
        Double avg = assessed == 0 ? null : Math.round(sum * 100.0 / assessed) / 100.0;
        String rankLabel = dashboardService.rankLabel(u.getRankId());
        String name = u.getFullName() == null ? u.getUsername() : u.getFullName();
        return new Row(u.getId(), u.getUsername(), name, rankLabel, g, rankOrder(rank),
                list.size(), done, active, overdue, onTime, rated, courses.size(), avg);
    }

    private static boolean inPeriod(UnitTask t, LocalDate from, LocalDate to) {
        return inPeriod(t.getCreatedAt() == null ? null : t.getCreatedAt().toLocalDate(), from, to);
    }

    private static boolean inPeriod(LocalDate given, LocalDate from, LocalDate to) {
        if (given == null) return from == null && to == null;
        return (from == null || !given.isBefore(from)) && (to == null || !given.isAfter(to));
    }

    private Map<Long, Rank> rankMap() {
        Map<Long, Rank> map = new HashMap<>();
        ranks.findAll().forEach(r -> map.put(r.getId(), r));
        return map;
    }

    private static int rankOrder(Rank rank) {
        if (rank == null || rank.getPriority() == null) return 999;
        try {
            return Integer.parseInt(rank.getPriority().trim());
        } catch (NumberFormatException e) {
            return 999;
        }
    }
}
