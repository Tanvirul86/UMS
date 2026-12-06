package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ums.model.DashboardStats;
import ums.model.DashboardStats.Activity;
import ums.model.DashboardStats.Check;
import ums.model.LoginHistory;
import ums.model.Rank;
import ums.model.auth.AuthRole;
import ums.model.auth.AuthUser;
import ums.repo.LoginHistoryRepository;
import ums.repo.RankRepository;
import ums.repo.auth.AuthUserRepository;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static java.util.Map.entry;

/**
 * Builds the home dashboard from the data the system really has:
 * <ul>
 *   <li>Unit Strength - Officers / JCOs / ORs / NCE / NCU from ums.manpower.strength.* in application.yml.</li>
 *   <li>Manpower cards (Auth / Held / Present / Absent) - from ums.manpower.* in application.yml until a parade state register exists.</li>
 *   <li>Open Tasks - none yet: there is no task register.</li>
 *   <li>Operational Readiness - manpower availability; equipment, training and logistics have no register yet.</li>
 *   <li>Recent Activities - logins (everything for SUPERADMIN/ADMIN, otherwise the user's own).</li>
 * </ul>
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    /** Legend order and colours of the Unit Strength donut. */
    private static final String[][] CATEGORIES = {
            {"Officers", "#2a87b8"}, {"JCOs", "#1dcd94"}, {"ORs", "#21a438"}, {"NCE", "#9bd35a"}, {"NCU", "#e0a63a"}};

    /** Manpower counts as "ready" from this share of personnel present. */
    private static final double MANPOWER_READY_PERCENT = 90.0;
    private static final int ACTIVITY_LIMIT = 8;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_YEAR = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    /** Fallback when a rank has no short name in the database; dotted style as on the dashboard design ("Maj. Nowsher Ali"). */
    private static final Map<String, String> RANK_ABBREVIATIONS = Map.ofEntries(
            entry("general", "Gen."), entry("lieutenant general", "Lt. Gen."), entry("major general", "Maj. Gen."),
            entry("brigadier general", "Brig. Gen."), entry("colonel", "Col."), entry("lieutenant colonel", "Lt. Col."),
            entry("major", "Maj."), entry("captain", "Capt."), entry("lieutenant", "Lt."), entry("second lieutenant", "2nd Lt."),
            entry("master warrant officer", "MWO"), entry("senior warrant officer", "SWO"), entry("warrant officer", "WO"),
            entry("sergeant", "Sgt."), entry("corporal", "Cpl."), entry("lance corporal", "L. Cpl."), entry("sainik", "Snk."));

    @Autowired
    private AuthUserRepository authUserRepository;
    @Autowired
    private RankRepository rankRepository;
    @Autowired
    private LoginHistoryRepository loginHistoryRepository;

    @Value("${ums.manpower.auth:0}")
    private long manpowerAuth;
    @Value("${ums.manpower.held:0}")
    private long manpowerHeld;
    @Value("${ums.manpower.present:0}")
    private long manpowerPresent;
    @Value("${ums.manpower.strength.officers:0}")
    private long strengthOfficers;
    @Value("${ums.manpower.strength.jcos:0}")
    private long strengthJcos;
    /** -1 = not set: Held minus the other categories. */
    @Value("${ums.manpower.strength.ors:-1}")
    private long strengthOrs;
    @Value("${ums.manpower.strength.nce:0}")
    private long strengthNce;
    @Value("${ums.manpower.strength.ncu:0}")
    private long strengthNcu;

    @Override
    public DashboardStats build(AuthUser user) {
        DashboardStats stats = new DashboardStats();
        LocalDate today = LocalDate.now();

        // ---- strength by category (ums.manpower.strength.* in application.yml; ORs default to Held minus the rest)
        long others = strengthOfficers + strengthJcos + strengthNce + strengthNcu;
        long ors = strengthOrs >= 0 ? strengthOrs : Math.max(0, manpowerHeld - others);
        long[] counts = {strengthOfficers, strengthJcos, ors, strengthNce, strengthNcu};
        long total = others + ors;
        stats.setTotalPersonnel(total);
        double start = 0;
        for (int i = 0; i < CATEGORIES.length; i++) {
            DashboardStats.Segment segment = new DashboardStats.Segment(CATEGORIES[i][0], counts[i], CATEGORIES[i][1]);
            if (total > 0) {
                segment.setDash(counts[i] * 100.0 / total);
                segment.setOffset(start);
                start += segment.getDash();
            }
            stats.getStrength().add(segment);
        }

        // ---- manpower (Auth / Held / Present from ums.manpower.* in application.yml; Absent = Held - Present)
        stats.setManpowerAuth(manpowerAuth);
        stats.setManpowerHeld(manpowerHeld);
        stats.setPresentToday(manpowerPresent);
        stats.setPresentPercent(manpowerHeld == 0 ? 0 : manpowerPresent * 100.0 / manpowerHeld);

        // ---- tasks / training (no task or training register exists yet)
        stats.setOpenTasks(0);
        stats.setOngoingTraining(0);

        // ---- readiness
        stats.setReadiness((int) Math.round(stats.getPresentPercent()));
        stats.setManpower(total == 0 ? Check.NONE
                : stats.getPresentPercent() >= MANPOWER_READY_PERCENT ? Check.OK : Check.WARN);

        stats.getActivities().addAll(activities(user, today));
        return stats;
    }

    @Override
    public String rankLabel(Long rankId) {
        if (rankId == null) {
            return null;
        }
        Rank rank = rankRepository.findById(rankId).orElse(null);
        if (rank == null) {
            return null;
        }
        if (rank.getShortName() != null && !rank.getShortName().isBlank()) {
            return rank.getShortName().trim();
        }
        if (rank.getEnName() == null || rank.getEnName().isBlank()) {
            return null;
        }
        String name = rank.getEnName().trim();
        return RANK_ABBREVIATIONS.getOrDefault(name.toLowerCase(Locale.ROOT), name);
    }

    @Override
    public String designation(AuthUser user) {
        for (AuthRole role : user.getAuthRoles()) {
            String authority = role.getAuthority();
            if ("SUPERADMIN".equalsIgnoreCase(authority)) {
                return "Super Admin";
            }
            if ("ADMIN".equalsIgnoreCase(authority)) {
                return "Administrator";
            }
            if (authority != null && !authority.isBlank()) {
                return authority.substring(0, 1).toUpperCase(Locale.ROOT) + authority.substring(1).toLowerCase(Locale.ROOT);
            }
        }
        return "";
    }

    // ------------------------------------------------------------------ helpers

    private static boolean isAdmin(AuthUser user) {
        for (AuthRole role : user.getAuthRoles()) {
            if ("SUPERADMIN".equalsIgnoreCase(role.getAuthority()) || "ADMIN".equalsIgnoreCase(role.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private List<Activity> activities(AuthUser user, LocalDate today) {
        boolean all = isAdmin(user);
        List<LoginHistory> logins = all
                ? loginHistoryRepository.findTop8ByLoggedInTimeIsNotNullOrderByLoggedInTimeDesc()
                : loginHistoryRepository.findTop8ByActionByAndLoggedInTimeIsNotNullOrderByLoggedInTimeDesc(user.getId());

        List<Activity> out = new ArrayList<>();
        Set<Long> userIds = new HashSet<>();
        logins.forEach(h -> {
            if (h.getActionBy() != null) {
                userIds.add(h.getActionBy());
            }
        });
        Map<Long, String> names = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (Object[] row : authUserRepository.findNamesByIdIn(userIds)) {
                names.put((Long) row[0], (String) row[1]);
            }
        }
        for (LoginHistory h : logins) {
            Timestamp at = h.getLoggedInTime();
            String who = names.getOrDefault(h.getActionBy(), "Unknown user");
            out.add(new Activity("i-login", "System Login – " + who, when(at.toLocalDateTime(), today), at.getTime()));
        }

        out.sort(Comparator.comparingLong(Activity::getSortKey).reversed());
        return out.size() > ACTIVITY_LIMIT ? new ArrayList<>(out.subList(0, ACTIVITY_LIMIT)) : out;
    }

    /** "Today, 10:00", "Yesterday, 17:45", "02 Dec, 09:15" or "09 Aug 2025, 10:01". */
    static String when(LocalDateTime time, LocalDate today) {
        LocalDate day = time.toLocalDate();
        String clock = time.format(TIME);
        if (day.equals(today)) {
            return "Today, " + clock;
        }
        if (day.equals(today.minusDays(1))) {
            return "Yesterday, " + clock;
        }
        return (day.getYear() == today.getYear() ? day.format(DAY) : day.format(DAY_YEAR)) + ", " + clock;
    }
}
