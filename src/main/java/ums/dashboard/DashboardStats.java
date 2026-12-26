package ums.dashboard;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything the home dashboard (templates/dashboard.html) shows. Built per request by DashboardService;
 * nothing here is stored.
 */
public class DashboardStats {

    private long totalPersonnel;
    private long presentToday;
    private double presentPercent;
    private long manpowerAuth;
    private long manpowerHeld;
    private final List<Duty> duties = new ArrayList<>();

    /** The next important events, soonest first (Upcoming Imp Events card). */
    private final List<Upcoming> upcoming = new ArrayList<>();

    /** Today's Daily Orders Part-1: whether posted, the text as safe HTML (DailyOrderService.toHtml), and who posted it. */
    private boolean orderPosted;
    private String orderHtml;
    private String orderUpdatedBy;
    private LocalDateTime orderUpdatedAt;

    public boolean isOrderPosted() { return orderPosted; }
    public void setOrderPosted(boolean orderPosted) { this.orderPosted = orderPosted; }

    public String getOrderHtml() { return orderHtml; }
    public void setOrderHtml(String orderHtml) { this.orderHtml = orderHtml; }

    public String getOrderUpdatedBy() { return orderUpdatedBy; }
    public void setOrderUpdatedBy(String orderUpdatedBy) { this.orderUpdatedBy = orderUpdatedBy; }

    public LocalDateTime getOrderUpdatedAt() { return orderUpdatedAt; }
    public void setOrderUpdatedAt(LocalDateTime orderUpdatedAt) { this.orderUpdatedAt = orderUpdatedAt; }

    /** Unit Strength views for the card's filter: the battalion first, then each company / section. */
    private final List<StrengthView> strengthViews = new ArrayList<>();

    public List<StrengthView> getStrengthViews() { return strengthViews; }

    /** Sum of the battalion's Unit Strength categories. */
    public long getTotalPersonnel() { return totalPersonnel; }
    public void setTotalPersonnel(long totalPersonnel) { this.totalPersonnel = totalPersonnel; }

    /** Authorised strength. */
    public long getManpowerAuth() { return manpowerAuth; }
    public void setManpowerAuth(long manpowerAuth) { this.manpowerAuth = manpowerAuth; }

    /** Strength held (on the posted strength). */
    public long getManpowerHeld() { return manpowerHeld; }
    public void setManpowerHeld(long manpowerHeld) { this.manpowerHeld = manpowerHeld; }

    /** Date of the earlier parade state the cards show because today's is not reported (null when today's is, or there is none). */
    private java.time.LocalDate paradeCarriedFrom;

    public java.time.LocalDate getParadeCarriedFrom() { return paradeCarriedFrom; }
    public void setParadeCarriedFrom(java.time.LocalDate paradeCarriedFrom) { this.paradeCarriedFrom = paradeCarriedFrom; }

    /** Employment, P/Lve and C/Lve of the parade state shown; null when none is reported. */
    private Integer employed, annualLeave, casualLeave;

    public Integer getEmployed() { return employed; }
    public void setEmployed(Integer employed) { this.employed = employed; }
    public Integer getAnnualLeave() { return annualLeave; }
    public void setAnnualLeave(Integer annualLeave) { this.annualLeave = annualLeave; }
    public Integer getCasualLeave() { return casualLeave; }
    public void setCasualLeave(Integer casualLeave) { this.casualLeave = casualLeave; }

    /** Held but not present. */
    public long getManpowerAbsent() { return Math.max(0, manpowerHeld - presentToday); }

    public long getPresentToday() { return presentToday; }
    public void setPresentToday(long presentToday) { this.presentToday = presentToday; }

    public double getPresentPercent() { return presentPercent; }
    public void setPresentPercent(double presentPercent) { this.presentPercent = presentPercent; }

    /** "97.3%" or "100%" */
    public String getPresentPercentLabel() {
        double rounded = Math.round(presentPercent * 10) / 10.0;
        return (rounded == Math.rint(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded)) + "%";
    }

    /** Unit Duty card: Duty Officer / JCO / NCO / Clk / Runner for today. */
    public List<Duty> getDuties() { return duties; }

    /** Whether today's duty has been set on the Unit Duty page. */
    private boolean dutyPosted;
    /** Today's duty comes from the Daily Orders (not set on the Unit Duty page). */
    private boolean dutyFromOrders;
    /** Date of the earlier duty shown because none is set for today (null when today's is set). */
    private java.time.LocalDate dutyCarriedFrom;

    public boolean isDutyPosted() { return dutyPosted; }
    public void setDutyPosted(boolean dutyPosted) { this.dutyPosted = dutyPosted; }
    public boolean isDutyFromOrders() { return dutyFromOrders; }
    public java.time.LocalDate getDutyCarriedFrom() { return dutyCarriedFrom; }
    public void setDutyCarriedFrom(java.time.LocalDate dutyCarriedFrom) { this.dutyCarriedFrom = dutyCarriedFrom; }
    public void setDutyFromOrders(boolean dutyFromOrders) { this.dutyFromOrders = dutyFromOrders; }

    public List<Upcoming> getUpcoming() { return upcoming; }

    /** One slice of the Unit Strength donut. dash/offset are percentages of the ring (pathLength = 100). */
    public static class Segment {
        private final String label;
        private final long count;
        private final String color;
        private double dash;
        private double offset;

        public Segment(String label, long count, String color) {
            this.label = label;
            this.count = count;
            this.color = color;
        }

        public String getLabel() { return label; }
        public long getCount() { return count; }
        public String getColor() { return color; }
        public double getDash() { return dash; }
        public void setDash(double dash) { this.dash = dash; }
        public double getOffset() { return offset; }
        public void setOffset(double offset) { this.offset = offset; }
    }

    /** Unit Strength of one choice in the card's filter (battalion, or a company / section). */
    public static class StrengthView {
        private final String key;
        private final String label;
        private final boolean configured;
        private final long total;
        private final List<Segment> segments;

        public StrengthView(String key, String label, boolean configured, long total, List<Segment> segments) {
            this.key = key;
            this.label = label;
            this.configured = configured;
            this.total = total;
            this.segments = segments;
        }

        /** "bn", "radio", "op", "hq" or "eme". */
        public String getKey() { return key; }
        public String getLabel() { return label; }
        /** False when no numbers are set for it in application.yml yet. */
        public boolean isConfigured() { return configured; }
        public long getTotal() { return total; }
        public List<Segment> getSegments() { return segments; }
    }

    /** One row of the Upcoming Imp Events card. */
    public static class Upcoming {
        private final String title, day, month, dateLabel, when, time, venue;
        private final boolean today;

        public Upcoming(String title, String day, String month, String dateLabel, String when, String time, String venue, boolean today) {
            this.title = title;
            this.day = day;
            this.month = month;
            this.dateLabel = dateLabel;
            this.when = when;
            this.time = time;
            this.venue = venue;
            this.today = today;
        }

        public String getTitle() { return title; }
        /** "16" and "Dec" for the date tile. */
        public String getDay() { return day; }
        public String getMonth() { return month; }
        /** "16 Dec 2026, Wed". */
        public String getDateLabel() { return dateLabel; }
        /** "Today", "Tomorrow", "in 10 days". */
        public String getWhen() { return when; }
        public String getTime() { return time; }
        public String getVenue() { return venue; }
        public boolean isToday() { return today; }
    }

    /** One row of the Unit Duty card. */
    public static class Duty {
        private final String label;
        private final String name;
        private final String icon;

        public Duty(String label, String name, String icon) {
            this.label = label;
            this.name = name;
            this.icon = icon;
        }

        public String getLabel() { return label; }
        /** Rank and name, or null when nobody is detailed. */
        public String getName() { return name; }
        /** Line icon id in ums-icons.svg. */
        public String getIcon() { return icon; }
    }
}
