package ums.dashboard;

import ums.auth.model.AuthRole;
import ums.auth.model.AuthUser;
import ums.master.Rank;
import ums.master.RankRepository;
import ums.module.dailyorder.DailyOrderService;
import ums.module.impevent.ImpEvent;
import ums.module.impevent.ImpEventService;
import ums.module.officers.OfficerEntry;
import ums.module.officers.OfficerEntryRepository;
import ums.module.paradestate.ParadeStateService;
import ums.module.unitduty.UnitDuty;
import ums.module.unitduty.UnitDutyService;
import ums.module.unitstrength.UnitStrength;
import ums.module.unitstrength.UnitStrengthService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static java.util.Map.entry;

/**
 * Builds the home dashboard:
 * <ul>
 *   <li>Manpower cards (Auth / Held / Present / Absent) - ums.manpower.* in application.yml until a parade state register exists.</li>
 *   <li>Unit Strength - Officers / JCOs / ORs / NCE / NCU of the battalion and each company, set on the Unit Strength page.</li>
 *   <li>Unit Duty - today's duty personnel, set on the Unit Duty page.</li>
 *   <li>Upcoming Imp Events - the next important events, added on the Imp Events page.</li>
 * </ul>
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_LABEL = DateTimeFormatter.ofPattern("dd MMM yyyy, EEE", Locale.ENGLISH);

    /** Legend order and colours of the Unit Strength donut. */
    private static final String[][] CATEGORIES = {
            {"Officers", "#2a87b8"}, {"JCOs", "#1dcd94"}, {"ORs", "#21a438"}, {"NCE", "#9bd35a"}, {"NCU", "#e0a63a"}};

    /** Fallback when a rank has no short name in the database; dotted style as on the dashboard design ("Maj. Rahman"). */
    private static final Map<String, String> RANK_ABBREVIATIONS = Map.ofEntries(
            entry("general", "Gen."), entry("lieutenant general", "Lt. Gen."), entry("major general", "Maj. Gen."),
            entry("brigadier general", "Brig. Gen."), entry("colonel", "Col."), entry("lieutenant colonel", "Lt. Col."),
            entry("major", "Maj."), entry("captain", "Capt."), entry("lieutenant", "Lt."), entry("second lieutenant", "2nd Lt."),
            entry("master warrant officer", "MWO"), entry("senior warrant officer", "SWO"), entry("warrant officer", "WO"),
            entry("sergeant", "Sgt."), entry("corporal", "Cpl."), entry("lance corporal", "L. Cpl."), entry("sainik", "Snk."));

    @Autowired
    private RankRepository rankRepository;
    @Autowired
    private OfficerEntryRepository officerEntryRepository;
    @Autowired
    private UnitStrengthService unitStrengthService;
    @Autowired
    private ParadeStateService paradeStateService;
    @Autowired
    private ImpEventService impEventService;
    @Autowired
    private DailyOrderService dailyOrderService;
    @Autowired
    private UnitDutyService unitDutyService;


    @Value("${ums.manpower.auth:0}")
    private long manpowerAuth;
    @Value("${ums.manpower.held:0}")
    private long manpowerHeld;
    @Value("${ums.manpower.present:0}")
    private long manpowerPresent;

    @Override
    public DashboardStats build(AuthUser user) {
        DashboardStats stats = new DashboardStats();
        LocalDate today = LocalDate.now();

        // ---- strength by category: battalion, then each company / section (edited on the Unit Strength page;
        //      a unit without stored numbers is "not set")
        Map<String, UnitStrength> strength = unitStrengthService.all();
        for (Map.Entry<String, String> unit : UnitStrengthService.UNITS.entrySet()) {
            UnitStrength s = strength.get(unit.getKey());
            long[] counts = s == null ? new long[CATEGORIES.length] : s.counts();
            stats.getStrengthViews().add(strengthView(unit.getKey(), unit.getValue(), s != null, counts));
        }
        stats.setTotalPersonnel(stats.getStrengthViews().get(0).getTotal());

        // ---- manpower: Held / Present = today's parade state (সর্বমোট / উপস্থিত জনবল), or the last one
        //      reported before today; when there is none, ums.manpower.* in application.yml; Auth from application.yml; Absent = Held - Present
        LocalDate paradeDate = paradeStateService.report(today).isPresent() ? today : paradeStateService.previousDate(today).orElse(null);
        ParadeStateService.Summary parade = paradeStateService.summary(paradeDate).orElse(null);
        long held = parade != null ? parade.held() : manpowerHeld;
        long present = parade != null ? parade.present() : manpowerPresent;
        stats.setManpowerAuth(manpowerAuth);
        stats.setManpowerHeld(held);
        stats.setPresentToday(present);
        stats.setPresentPercent(held == 0 ? 0 : present * 100.0 / held);
        if (parade != null && !paradeDate.equals(today)) stats.setParadeCarriedFrom(paradeDate);
        // Employment / P/Lve / C/Lve have no default: not shown as a number until a parade state is reported
        if (parade != null) {
            stats.setEmployed(parade.employed());
            stats.setAnnualLeave(parade.annualLeave());
            stats.setCasualLeave(parade.casualLeave());
        }

        // ---- today's unit duty: set day by day on the Unit Duty page; when not set there, the duty detailed for
        // today in the Daily Orders Part-1 (পাহারা এবং কর্তব্য)
        // and when neither has it, the last duty set (carried forward until a new one is set)
        UnitDuty duty = unitDutyService.forDate(today).orElse(null);
        stats.setDutyPosted(duty != null);
        Map<String, String> fromOrders = duty == null ? unitDutyService.fromOrders(today) : Map.of();
        stats.setDutyFromOrders(duty == null && !fromOrders.isEmpty());
        if (duty == null && fromOrders.isEmpty()) {
            duty = unitDutyService.lastBefore(today).orElse(null);
            if (duty != null) stats.setDutyCarriedFrom(duty.getDutyDate());
        }
        stats.getDuties().add(new DashboardStats.Duty("Duty Officer", duty == null ? fromOrders.get("officer") : blankToNull(duty.getOfficer()), "i-user-check"));
        stats.getDuties().add(new DashboardStats.Duty("Duty JCO", duty == null ? fromOrders.get("jco") : blankToNull(duty.getJco()), "i-shield"));
        stats.getDuties().add(new DashboardStats.Duty("Duty NCO", duty == null ? fromOrders.get("nco") : blankToNull(duty.getNco()), "i-user"));
        stats.getDuties().add(new DashboardStats.Duty("Duty Clk", duty == null ? fromOrders.get("clk") : blankToNull(duty.getClk()), "i-file"));
        stats.getDuties().add(new DashboardStats.Duty("Duty Runner", duty == null ? fromOrders.get("runner") : blankToNull(duty.getRunner()), "i-arrow-right"));

        // ---- upcoming important events (added on the Imp Events page)
        for (ImpEvent e : impEventService.nextEvents(today)) {
            stats.getUpcoming().add(new DashboardStats.Upcoming(e.getTitle(),
                    e.getEventDate().format(DAY), e.getEventDate().format(MONTH), e.getEventDate().format(DATE_LABEL),
                    ImpEventService.whenLabel(e.getEventDate(), today), e.getEventTime(), e.getVenue(),
                    e.getEventDate().equals(today)));
        }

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
                return isCo(user) ? "CO" : "Administrator";
            }
            if ("ADJT".equalsIgnoreCase(authority)) {
                return "Adjt";
            }
            if ("BSM".equalsIgnoreCase(authority)) {
                return "BSM";
            }
            if ("CSM".equalsIgnoreCase(authority)) {
                return "CSM";
            }
            if ("COY_COMD".equalsIgnoreCase(authority)) {
                return "Coy Comd";
            }
            if (authority != null && !authority.isBlank()) {
                return authority.substring(0, 1).toUpperCase(Locale.ROOT) + authority.substring(1).toLowerCase(Locale.ROOT);
            }
        }
        return "";
    }

    // ------------------------------------------------------------------ helpers

    /** True when the user's BA No is the officer marked as CO (অধিনায়ক) on the Officers list. */
    private boolean isCo(AuthUser user) {
        String baNo = user.getBaNo();
        if (baNo == null || baNo.isBlank()) return false;
        for (OfficerEntry officer : officerEntryRepository.findByStatusOrderBySeqAscIdAsc(OfficerEntry.Status.ACTIVE)) {
            String appt = officer.getAppointment() == null ? "" : officer.getAppointment().trim();
            if (baNo.trim().equalsIgnoreCase(officer.getBaNo())
                    && (appt.startsWith("অধিনায়ক") || appt.equalsIgnoreCase("CO"))) {
                return true;
            }
        }
        return false;
    }

    /** Donut segments (percent of the ring) and legend rows for one set of counts in CATEGORIES order. */
    private static DashboardStats.StrengthView strengthView(String key, String label, boolean configured, long[] counts) {
        long total = 0;
        for (long n : counts) total += n;
        List<DashboardStats.Segment> segments = new ArrayList<>();
        double start = 0;
        for (int i = 0; i < CATEGORIES.length; i++) {
            DashboardStats.Segment segment = new DashboardStats.Segment(CATEGORIES[i][0], counts[i], CATEGORIES[i][1]);
            if (total > 0) {
                segment.setDash(counts[i] * 100.0 / total);
                segment.setOffset(start);
                start += segment.getDash();
            }
            segments.add(segment);
        }
        return new DashboardStats.StrengthView(key, label, configured, total, segments);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

}
