package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ums.model.DashboardStats;
import ums.model.Rank;
import ums.model.auth.AuthRole;
import ums.model.auth.AuthUser;
import ums.repo.RankRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

import static java.util.Map.entry;

/**
 * Builds the home dashboard:
 * <ul>
 *   <li>Manpower cards (Auth / Held / Present / Absent) - ums.manpower.* in application.yml until a parade state register exists.</li>
 *   <li>Unit Strength - Officers / JCOs / ORs / NCE / NCU from ums.manpower.strength.* in application.yml.</li>
 *   <li>Unit Duty - ums.duty.* in application.yml.</li>
 *   <li>Event Update - today's message posted on the Event Update page.</li>
 * </ul>
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    /** Legend order and colours of the Unit Strength donut. */
    private static final String[][] CATEGORIES = {
            {"Officers", "#2a87b8"}, {"JCOs", "#1dcd94"}, {"ORs", "#21a438"}, {"NCE", "#9bd35a"}, {"NCU", "#e0a63a"}};

    /** Fallback when a rank has no short name in the database; dotted style as on the dashboard design ("Maj. Nowsher Ali"). */
    private static final Map<String, String> RANK_ABBREVIATIONS = Map.ofEntries(
            entry("general", "Gen."), entry("lieutenant general", "Lt. Gen."), entry("major general", "Maj. Gen."),
            entry("brigadier general", "Brig. Gen."), entry("colonel", "Col."), entry("lieutenant colonel", "Lt. Col."),
            entry("major", "Maj."), entry("captain", "Capt."), entry("lieutenant", "Lt."), entry("second lieutenant", "2nd Lt."),
            entry("master warrant officer", "MWO"), entry("senior warrant officer", "SWO"), entry("warrant officer", "WO"),
            entry("sergeant", "Sgt."), entry("corporal", "Cpl."), entry("lance corporal", "L. Cpl."), entry("sainik", "Snk."));

    @Autowired
    private RankRepository rankRepository;
    @Autowired
    private EventUpdateService eventUpdateService;
    @Autowired
    private DailyOrderService dailyOrderService;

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
    @Value("${ums.duty.officer:}")
    private String dutyOfficer;
    @Value("${ums.duty.jco:}")
    private String dutyJco;
    @Value("${ums.duty.nco:}")
    private String dutyNco;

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

        // ---- unit duty (ums.duty.* in application.yml)
        stats.getDuties().add(new DashboardStats.Duty("Duty Officer", blankToNull(dutyOfficer), "i-user-check"));
        stats.getDuties().add(new DashboardStats.Duty("Duty JCO", blankToNull(dutyJco), "i-shield"));
        stats.getDuties().add(new DashboardStats.Duty("Duty NCO", blankToNull(dutyNco), "i-user"));

        // ---- today's event update (posted on the Event Update page)
        eventUpdateService.forDate(today).ifPresent(update -> {
            List<EventUpdateParser.Event> events = EventUpdateParser.parse(update.getRawText());
            EventUpdateParser.markProgress(events, LocalTime.now());
            stats.setEventPosted(true);
            stats.setEvents(events);
            stats.setEventRaw(update.getRawText());
            stats.setEventUpdatedBy(update.getUpdatedByName());
            stats.setEventUpdatedAt(update.getUpdatedAt());
        });

        // ---- today's daily orders part-1 (posted on the Daily Orders page)
        dailyOrderService.forDate(today).ifPresent(order -> {
            stats.setOrderPosted(true);
            stats.setOrderHtml(DailyOrderService.toHtml(order.getRawText()));
            stats.setOrderUpdatedBy(order.getUpdatedByName());
            stats.setOrderUpdatedAt(order.getUpdatedAt());
        });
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

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

}
