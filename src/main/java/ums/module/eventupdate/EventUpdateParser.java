package ums.module.eventupdate;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the Event Update message as it is sent on WhatsApp:
 * <pre>
 * *Event Update*
 *
 * 1.  0700 hrs: *CO's Parade Final*
 * RV: Trg Grd
 * Atnd: All Concerned
 *
 * 12. *BATB, Mohakhali Duty*
 * Duration: 01-30 Dec 2026
 * </pre>
 * A line starting with a number and a dot starts an event; "0700 hrs" (or "1600-1700 hrs", or
 * "1130 hrs (To be atnd 1120 hrs)") before the colon is its time, the *starred* text its title, and the lines
 * under it are "Key: value" details. Lines before the first event (the heading) are ignored.
 */
public final class EventUpdateParser {

    private static final Pattern ITEM = Pattern.compile("^\\s*(\\d{1,3})\\s*[.)]\\s*(.*)$");
    private static final Pattern TIME_AND_TITLE = Pattern.compile("^(\\d{3,4}(?:\\s*-\\s*\\d{3,4})?\\s*hrs?\\b[^:]*):\\s*(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern START = Pattern.compile("^(\\d{1,2})(\\d{2})");
    private static final Pattern END = Pattern.compile("^\\d{3,4}\\s*-\\s*(\\d{1,2})(\\d{2})");
    private static final Pattern SHORT_TIME = Pattern.compile("^(\\d{3,4}(?:\\s*-\\s*\\d{3,4})?)");
    private static final Pattern DETAIL =Pattern.compile("^([^:]{1,30}):\\s*(.*)$");

    private EventUpdateParser() { }

    public static List<Event> parse(String text) {
        List<Event> events = new ArrayList<>();
        if (text == null) {
            return events;
        }
        Event current = null;
        for (String raw : text.replace("\r", "").split("\n")) {
            String line = raw.replace('\t', ' ').replaceAll("\\s+", " ").trim();
            if (line.isEmpty()) {
                continue;
            }
            Matcher item = ITEM.matcher(line);
            if (item.matches()) {
                current = startEvent(Integer.parseInt(item.group(1)), item.group(2).trim());
                events.add(current);
            } else if (current != null) {
                addDetail(current, clean(line));
            }
        }
        return events;
    }

    private static Event startEvent(int no, String rest) {
        String time = null;
        String title = rest;
        String after = null;
        int open = rest.indexOf('*');
        int close = open < 0 ? -1 : rest.indexOf('*', open + 1);
        if (open >= 0 && close > open) {
            title = rest.substring(open + 1, close).trim();
            time = rest.substring(0, open).trim();
            after = rest.substring(close + 1).trim();
        } else {
            Matcher m = TIME_AND_TITLE.matcher(rest);
            if (m.matches()) {
                time = m.group(1).trim();
                title = m.group(2).trim();
            }
        }
        if (time != null) {
            time = time.replaceAll("[:\\s]+$", "").trim();
            if (time.isEmpty()) time = null;
        }
        Event event = new Event(no, time, clean(title));
        if (after != null && !after.isEmpty()) {
            addDetail(event, clean(after));
        }
        return event;
    }

    private static void addDetail(Event event, String line) {
        if (line.isEmpty()) {
            return;
        }
        Matcher m = DETAIL.matcher(line);
        if (m.matches()) {
            event.details.add(new Detail(m.group(1).trim(), m.group(2).trim()));
        } else if (!event.details.isEmpty()) {
            Detail last = event.details.get(event.details.size() - 1);
            last.value = (last.value + " " + line).trim();
        } else {
            event.details.add(new Detail(null, line));
        }
    }

    /**
     * WhatsApp bold / italic / strike markers are dropped. An underscore inside a word (a link such as
     * .../some_page, a file name) is kept: only one at the start or end of a word is an italic marker.
     */
    private static String clean(String s) {
        return s.replaceAll("[*~]", "")
                .replaceAll("(?U)(?<!\\w)_|_(?!\\w)", "")
                .replaceAll("\\s+", " ").trim();
    }

    // ------------------------------------------------------------------ result

    public static final class Event {
        private final int no;
        private final String time;
        private final String title;
        private final List<Detail> details = new ArrayList<>();
        private final LocalTime start;
        private final LocalTime end;
        /** "past", "now", "next" or "" for the dashboard, set by markProgress. */
        private String state = "";

        Event(int no, String time, String title) {
            this.no = no;
            this.time = time;
            this.title = title;
            this.start = clock(time == null ? null : START.matcher(time));
            this.end = clock(time == null ? null : END.matcher(time));
        }

        private static LocalTime clock(Matcher m) {
            if (m == null || !m.find()) return null;
            int h = Integer.parseInt(m.group(1));
            int min = Integer.parseInt(m.group(2));
            return h < 24 && min < 60 ? LocalTime.of(h, min) : null;
        }

        public int getNo() { return no; }
        /** As written, e.g. "0700 hrs" or "1600-1700 hrs"; null when the event has no time. */
        public String getTime() { return time; }
        public String getTitle() { return title; }
        public List<Detail> getDetails() { return details; }
        public LocalTime getStart() { return start; }
        public String getState() { return state; }

        /** "0700" or "1600-1700" for the time badge; null when the event has no time. */
        public String getShortTime() {
            if (time == null) return null;
            Matcher m = SHORT_TIME.matcher(time);
            return m.find() ? m.group(1).replaceAll("\\s", "") : time;
        }

        /** The written time when it says more than the badge, e.g. "1130 hrs (To be atnd 1120 hrs)"; else null. */
        public String getTimeNote() {
            String shortTime = getShortTime();
            if (time == null || shortTime == null) return null;
            String plain = time.replaceAll("\\s", "").toLowerCase(java.util.Locale.ROOT);
            return plain.equals(shortTime + "hrs") || plain.equals(shortTime + "hr") || plain.equals(shortTime) ? null : time;
        }
    }

    public static final class Detail {
        private final String key;
        private String value;

        Detail(String key, String value) {
            this.key = key;
            this.value = value;
        }

        /** "RV", "Atnd", "Dress"...; null for a line without a key. */
        public String getKey() { return key; }
        public String getValue() { return value; }
    }

    /**
     * For today's list: events whose time has passed are "past", one running now (a range like 1600-1700) is
     * "now", and the first one still to come is "next". Events without a time are left as they are.
     */
    public static void markProgress(List<Event> events, LocalTime now) {
        boolean nextSet = false;
        for (Event e : events) {
            if (e.start == null) continue;
            if (e.end != null && !now.isBefore(e.start) && now.isBefore(e.end)) {
                e.state = "now";
            } else if (e.start.isBefore(now)) {
                e.state = "past";
            } else if (!nextSet) {
                e.state = "next";
                nextSet = true;
            }
        }
    }
}
