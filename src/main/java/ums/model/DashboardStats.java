package ums.model;

import ums.service.EventUpdateParser;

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
    private final List<Segment> strength = new ArrayList<>();
    private final List<Duty> duties = new ArrayList<>();

    /** Today's Event Update: whether one was posted, its events, and who posted it. */
    private boolean eventPosted;
    private List<EventUpdateParser.Event> events = new ArrayList<>();
    private String eventRaw;
    private String eventUpdatedBy;
    private LocalDateTime eventUpdatedAt;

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

    /** Sum of the Unit Strength categories (centre of the donut). */
    public long getTotalPersonnel() { return totalPersonnel; }
    public void setTotalPersonnel(long totalPersonnel) { this.totalPersonnel = totalPersonnel; }

    /** Authorised strength. */
    public long getManpowerAuth() { return manpowerAuth; }
    public void setManpowerAuth(long manpowerAuth) { this.manpowerAuth = manpowerAuth; }

    /** Strength held (on the posted strength). */
    public long getManpowerHeld() { return manpowerHeld; }
    public void setManpowerHeld(long manpowerHeld) { this.manpowerHeld = manpowerHeld; }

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

    /** Unit strength by category, in legend order. */
    public List<Segment> getStrength() { return strength; }

    /** Unit Duty card: Duty Officer / JCO / NCO. */
    public List<Duty> getDuties() { return duties; }

    public boolean isEventPosted() { return eventPosted; }
    public void setEventPosted(boolean eventPosted) { this.eventPosted = eventPosted; }

    public List<EventUpdateParser.Event> getEvents() { return events; }
    public void setEvents(List<EventUpdateParser.Event> events) { this.events = events; }

    /** The posted text, shown as it is when no numbered events could be read from it. */
    public String getEventRaw() { return eventRaw; }
    public void setEventRaw(String eventRaw) { this.eventRaw = eventRaw; }

    public String getEventUpdatedBy() { return eventUpdatedBy; }
    public void setEventUpdatedBy(String eventUpdatedBy) { this.eventUpdatedBy = eventUpdatedBy; }

    public LocalDateTime getEventUpdatedAt() { return eventUpdatedAt; }
    public void setEventUpdatedAt(LocalDateTime eventUpdatedAt) { this.eventUpdatedAt = eventUpdatedAt; }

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
