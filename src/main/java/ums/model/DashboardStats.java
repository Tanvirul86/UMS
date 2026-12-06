package ums.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the home dashboard (templates/dashboard.html) shows. Built per request by DashboardService;
 * nothing here is stored.
 */
public class DashboardStats {

    /** Status of one row in the Operational Readiness checklist. */
    public enum Check { OK, WARN, NONE }

    private long totalPersonnel;
    private long presentToday;
    private double presentPercent;
    private long ongoingTraining;
    private long openTasks;
    private int readiness;
    private Check manpower = Check.NONE;
    private Check equipment = Check.NONE;
    private Check training = Check.NONE;
    private Check logistics = Check.NONE;
    private final List<Segment> strength = new ArrayList<>();
    private final List<Activity> activities = new ArrayList<>();

    public long getTotalPersonnel() { return totalPersonnel; }
    public void setTotalPersonnel(long totalPersonnel) { this.totalPersonnel = totalPersonnel; }

    private long manpowerAuth;
    private long manpowerHeld;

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

    public long getOngoingTraining() { return ongoingTraining; }
    public void setOngoingTraining(long ongoingTraining) { this.ongoingTraining = ongoingTraining; }

    public long getOpenTasks() { return openTasks; }
    public void setOpenTasks(long openTasks) { this.openTasks = openTasks; }

    public int getReadiness() { return readiness; }
    public void setReadiness(int readiness) { this.readiness = readiness; }

    public Check getManpower() { return manpower; }
    public void setManpower(Check manpower) { this.manpower = manpower; }

    public Check getEquipment() { return equipment; }
    public void setEquipment(Check equipment) { this.equipment = equipment; }

    public Check getTraining() { return training; }
    public void setTraining(Check training) { this.training = training; }

    public Check getLogistics() { return logistics; }
    public void setLogistics(Check logistics) { this.logistics = logistics; }

    /** The Operational Readiness checklist, in display order. */
    public List<CheckRow> getChecklist() {
        return List.of(new CheckRow("Manpower", manpower), new CheckRow("Equipment", equipment),
                new CheckRow("Training", training), new CheckRow("Logistics", logistics));
    }

    /** Unit strength by category, in legend order. */
    public List<Segment> getStrength() { return strength; }

    /** Newest first. */
    public List<Activity> getActivities() { return activities; }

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

    /** One row of the readiness checklist; state is "ok", "warn" or "none" (used as a CSS class). */
    public static class CheckRow {
        private final String label;
        private final Check check;

        public CheckRow(String label, Check check) {
            this.label = label;
            this.check = check;
        }

        public String getLabel() { return label; }
        public String getState() { return check.name().toLowerCase(java.util.Locale.ROOT); }
        public String getTitle() {
            switch (check) {
                case OK: return label + ": ready";
                case WARN: return label + ": below the ready level";
                default: return label + ": not tracked in the system yet";
            }
        }
    }

    /** One line of Recent Activities. icon is an id in images/ums-icons.svg. */
    public static class Activity {
        private final String icon;
        private final String title;
        private final String when;
        private final long sortKey;

        public Activity(String icon, String title, String when, long sortKey) {
            this.icon = icon;
            this.title = title;
            this.when = when;
            this.sortKey = sortKey;
        }

        public String getIcon() { return icon; }
        public String getTitle() { return title; }
        public String getWhen() { return when; }
        public long getSortKey() { return sortKey; }
    }
}
