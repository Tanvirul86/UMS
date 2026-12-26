package ums.module.paradestate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * The layout of the daily morning parade state (দৈনিক মর্নিং প্যারেড বিবরণী) as the unit's paper form: entry rows and
 * the rows that are worked out, the companies' columns and the total columns. Values are stored per (row, column);
 * see ParadeStateService for the sums.
 */
public final class ParadeLayout {

    private ParadeLayout() { }

    /** INPUT = typed in; SUM rows are worked out from other rows. */
    public enum Kind { INPUT, SUM }

    /** Which block of rows a row belongs to (for the sums). */
    public enum Section { PARADE, DUTY, ABSENT, RESULT }

    public record Row(String key, String label, Kind kind, Section section) {
        public boolean isInput() { return kind == Kind.INPUT; }
        /** Added by the user for a date (not on the form itself). */
        public boolean isCustom() { return customSection(key) != null; }
    }

    /** One entry column: company / section key + label, and the rank group ("off", "jco", "or", "nce", "ncu", "civ"). */
    public record Column(String key, String unit, String unitLabel, String rank, String rankLabel) { }

    public record Group(String unitLabel, int span) { }

    public static final List<Column> COLUMNS;
    /** The total columns: one per rank group, then the grand total. */
    public static final List<String[]> TOTALS = List.of(
            new String[]{"off", "অফিসার"}, new String[]{"jco", "জেসিও"}, new String[]{"or", "ওআর"},
            new String[]{"nce", "এনসি(ই)"}, new String[]{"ncu", "এনসি(ইউ)"},
            new String[]{"civ", "অসামরিক"});
    public static final List<Group> GROUPS;
    public static final List<Row> ROWS;

    static {
        List<Column> c = new ArrayList<>();
        addUnit(c, "bhq", "বিএইচকিউ", "off", "jco", "or");
        addUnit(c, "hq", "সদর কোম্পানী", "off", "jco", "or", "nce", "ncu", "civ");
        addUnit(c, "op", "ওপি কোং", "off", "jco", "or");
        addUnit(c, "radio", "রেডিও কোং", "off", "jco", "or");
        addUnit(c, "eme", "ইএমই", "jco", "or");
        COLUMNS = Collections.unmodifiableList(c);

        List<Group> g = new ArrayList<>();
        String last = null;
        int span = 0;
        for (Column col : c) {
            if (!col.unitLabel().equals(last)) {
                if (last != null) g.add(new Group(last, span));
                last = col.unitLabel();
                span = 0;
            }
            span++;
        }
        g.add(new Group(last, span));
        GROUPS = Collections.unmodifiableList(g);

        List<Row> r = new ArrayList<>();
        in(r, "parade", "প্যারেডে হাজির", Section.PARADE);
        in(r, "sick", "মর্নিং সিক", Section.PARADE);
        in(r, "check", "চেক প্যারেড", Section.PARADE);
        in(r, "parade_x1", "অন্যান্য (১)", Section.PARADE);
        in(r, "parade_x2", "অন্যান্য (২)", Section.PARADE);
        sum(r, "total_parade", "মোট প্যারেডে হাজির");

        String[][] duties = {
                {"d_jco", "ডিউটি জেসিও"}, {"d_nco", "ডিউটি এনসিও"}, {"d_qgd", "কোয়ার্টার গার্ড/ বিরত"},
                {"d_sbgd", "সেনা ভবন গার্ড/ এজির বাংলো"}, {"d_cmh", "এটেন্ডেন্স/সিএমএইচ"}, {"d_picket", "পিকেট ডিউটি"},
                {"d_mt", "এমটি গ্যারেজ ডিউটি"}, {"d_clk", "কর্তব্যরত করণিক/ রানার"}, {"d_orderly", "ব্যাটালিয়ন অর্ডালী"},
                {"d_corunner", "অধিনায়ক রানার"}, {"d_ammo", "এ্যামোঃ গার্ড/ কয়েদী গার্ড"}, {"d_centre", "সেন্টার গ/ সাব সেন্টার"},
                {"d_offmess", "অফিসার্স মেস-সি"}, {"d_jcomess", "জেসিও মেস তুরাগ"}, {"d_cook", "সৈনিক মেস পাচক"},
                {"d_messnco", "সৈনিক মেস এনসিও"}, {"d_fdmess", "ফিল্ড মেস"}, {"d_2icrunner", "উপ-অধিনায়ক/ ওসি'র রানার"},
                {"d_emewksp", "ইএমই ওয়ার্কশপ/ ওয়েল্ডার"}, {"d_157wksp", "১৫৭ ফিল্ড ওয়ার্কশপ/ কাঃ পরিদর্শন"},
                {"d_vsoq", "সেট অপারেটর/ VSOQ"}, {"d_testtrial", "টেস্ট এন্ড ট্রায়াল"},
                {"d_bhqoffice", "বিএইচকিউ অফিস/ ট্রেনিং/ ওআরএস"}, {"d_games", "ফুটবল/ভলিবল/বাস্কেটবল/হকি/ তদন্ত"},
                {"d_photo", "ফটোশপ"}, {"d_canteen", "ইউনিট ক্যান্টিন"}, {"d_linesick", "লাইন সিক/ পিপিজিএফ/ রক্তদাতা"},
                {"d_cmhreport", "অন্তর্বর্তী/ সিএমএইচ রিপোর্ট"}, {"d_signd", "রিপিডি/সিগডি/আইএসএসবি/কুইজ"},
                {"d_satcom", "স্যাটকম/ আযান কেরাত/ তুর্কি ল্যাব"}, {"d_school", "১১সিগঃ/ইডব্লিউ/ গার্লস পাবলিক স্কুল"},
                {"d_scout", "স্কাউট/ ফিমা/ মাটিকাটা/ এক্স এরিয়া"}, {"d_assb", "এএসএসবি/বেজ ওয়ার্কশপ/ ফায়ার"},
                {"d_nc", "এনসি (ই)/ এনসি (ইউ)"}, {"d_wk_area", "ওয়ার্কিং সেনা প্রাঙ্গন/ মেস-সি"},
                {"d_wk_garden", "ওয়ার্কিং ঃ কোয়/বাগান/ আইপিএফটি"}, {"d_wk_sports", "ওয়ার্কিং/ স্পোর্টস কর্নার"},
                {"d_cctv", "সিসিটিভি / সেনাসদর হেলমেট"}, {"d_exam", "২য় আসনধারী/ পরীক্ষার্থী/ বাড়ার"},
                {"d_vip", "VIP রানার"}, {"d_skb", "সেনা কল্যাণ সংস্থা/ সেপকস"}, {"d_rp_bijoy", "আরপিঃ বিজয় কেবেল/ টিসিএসসি"},
                {"d_rp", "ব্যাটালিয়ন আরপি ডিউটি"}, {"d_misc", "বিবিধ টাস্ক"}};
        for (String[] d : duties) in(r, d[0], d[1], Section.DUTY);
        sum(r, "employed", "নিয়োগ জনবল");
        sum(r, "present", "উপস্থিত জনবল");

        String[][] away = {
                {"a_annual", "বাৎসরিক ছুটি"}, {"a_casual", "সাময়িক ছুটি"}, {"a_recreation", "চিত্ত বিনোদন ছুটি"},
                {"a_medical", "ডাক্তারি ছুটি/ মাতৃকালীন ছুটি"}, {"a_course", "কোর্স"}, {"a_command", "কমান্ড"},
                {"a_awol", "এডব্লিউওএল/ ওএসএল"}, {"a_hospital", "হাসপাতাল"}, {"a_other", "অন্যান্য"}};
        for (String[] a : away) in(r, a[0], a[1], Section.ABSENT);
        sum(r, "absent", "অনুপস্থিত জনবল");
        sum(r, "grand", "সর্বমোট জনবল");
        ROWS = Collections.unmodifiableList(r);
    }

    /** Duties added on the Duty Allot page (DutyTypeService), key "d_u<id>": shown at the end of the duty rows. */
    private static volatile List<Row> addedDuties = List.of();
    /** Names of every added duty, also deleted ones, for old records. */
    private static volatile Map<String, String> addedLabels = Map.of();

    /** Called by DutyTypeService whenever the added duties change. */
    public static void setAddedDuties(Map<String, String> duties) {
        List<Row> list = new ArrayList<>();
        duties.forEach((key, label) -> list.add(new Row(key, label, Kind.INPUT, Section.DUTY)));
        addedDuties = Collections.unmodifiableList(list);
        Map<String, String> labels = new java.util.HashMap<>(addedLabels);
        labels.putAll(duties);
        addedLabels = Collections.unmodifiableMap(labels);
    }

    /** "d_u12": a duty added on the Duty Allot page. */
    public static boolean isAddedDuty(String key) {
        return key != null && key.matches("d_u[0-9]{1,9}");
    }

    /** The form's rows with the added duties at the end of the duty rows. */
    public static List<Row> rows() {
        List<Row> extra = addedDuties;
        if (extra.isEmpty()) return ROWS;
        List<Row> out = new ArrayList<>(ROWS.size() + extra.size());
        for (Row row : ROWS) {
            if (row.key().equals("employed")) out.addAll(extra);
            out.add(row);
        }
        return Collections.unmodifiableList(out);
    }

    /** A row's name: a form row, an added duty (also one deleted since), else the key itself. */
    public static String label(String key) {
        for (Row r : rows()) if (r.key().equals(key)) return r.label();
        return addedLabels.getOrDefault(key, key);
    }

    private static void addUnit(List<Column> c, String unit, String unitLabel, String... ranks) {
        for (String rank : ranks) {
            c.add(new Column(unit + "_" + rank, unit, unitLabel, rank, rankLabel(rank)));
        }
    }

    public static String rankLabel(String rank) {
        return switch (rank) {
            case "off" -> "অফিসার";
            case "jco" -> "জেসিও";
            case "or" -> "ওআর";
            case "nce" -> "এনসি(ই)";
            case "ncu" -> "এনসি(ইউ)";
            default -> "অসামরিক";
        };
    }

    private static void in(List<Row> r, String key, String label, Section section) {
        r.add(new Row(key, label, Kind.INPUT, section));
    }

    private static void sum(List<Row> r, String key, String label) {
        r.add(new Row(key, label, Kind.SUM, Section.RESULT));
    }

    public static boolean isColumn(String key) {
        return COLUMNS.stream().anyMatch(c -> c.key().equals(key));
    }

    /** The section of an added row's key ("xp1" parade, "xd1" duty, "xa1" absent), or null when it is not such a key. */
    public static Section customSection(String key) {
        if (!key.matches("x[pda][0-9]{1,3}")) return null;
        return switch (key.charAt(1)) {
            case 'p' -> Section.PARADE;
            case 'd' -> Section.DUTY;
            default -> Section.ABSENT;
        };
    }

    /** The form's rows with the added rows (key -> label), each at the end of its section. */
    public static List<Row> rows(Map<String, String> custom) {
        if (custom.isEmpty()) return rows();
        List<Row> out = new ArrayList<>();
        for (Row row : rows()) {
            Section ends = switch (row.key()) {
                case "total_parade" -> Section.PARADE;
                case "employed" -> Section.DUTY;
                case "absent" -> Section.ABSENT;
                default -> null;
            };
            if (ends != null) custom.forEach((key, label) -> {
                if (customSection(key) == ends) in(out, key, label, ends);
            });
            out.add(row);
        }
        return out;
    }

    public static boolean isInputRow(String key) {
        return rows().stream().anyMatch(r -> r.key().equals(key) && r.isInput());
    }
}
