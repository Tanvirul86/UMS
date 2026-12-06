package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.OfficerEntry;
import ums.model.OfficerEntry.Section;
import ums.model.OfficerEntry.Status;
import ums.model.OfficerRollMeta;
import ums.repo.OfficerEntryRepository;
import ums.repo.OfficerRollMetaRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Officers' nominal roll (নামীয় তালিকা - অফিসার) kept as data instead of a PDF: officers are added when posted in,
 * edited, moved, posted out (kept as history) or deleted. Held per rank is counted from the POSTED section.
 */
@Service
public class OfficerRollService {

    /** Rank key, Bangla, English short form, in seniority order. */
    public static final List<String[]> RANKS = List.of(
            new String[]{"BRIG", "ব্রিগেডিয়ার জেনারেল", "Brig Gen"},
            new String[]{"COL", "কর্নেল", "Col"},
            new String[]{"LTCOL", "লেঃ কর্নেল", "Lt Col"},
            new String[]{"MAJ", "মেজর", "Maj"},
            new String[]{"CAPT", "ক্যাপ্টেন", "Capt"},
            new String[]{"LT", "লেঃ", "Lt"},
            new String[]{"2LT", "২/লেঃ", "2Lt"});

    /** Ranks of the Auth and Held state. */
    public static final List<String> STATE_RANKS = List.of("LTCOL", "MAJ", "CAPT", "LT");

    public static final Map<Section, String> SECTION_TITLES = Map.of(
            Section.POSTED, "নামীয় তালিকা",
            Section.ATTACHED, "অস্থায়ী সংযুক্তি",
            Section.EXTRA, "অতিরিক্ত জনবল");

    @Autowired
    private OfficerEntryRepository entries;
    @Autowired
    private OfficerRollMetaRepository metas;

    public record Group(Section section, String title, List<OfficerEntry> officers) { }

    public record StateCell(String rank, String label, int auth, int held) { }

    @Transactional(readOnly = true)
    public List<Group> roll() {
        List<OfficerEntry> all = entries.findByStatusOrderBySeqAscIdAsc(Status.ACTIVE);
        OfficerRollMeta meta = meta();
        List<Group> out = new ArrayList<>();
        for (Section s : Section.values()) {
            List<OfficerEntry> list = all.stream().filter(o -> o.getSection() == s).toList();
            String title = s == Section.ATTACHED && meta.getAttachedTitle() != null ? meta.getAttachedTitle() : SECTION_TITLES.get(s);
            out.add(new Group(s, title, list));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<OfficerEntry> postedOut() {
        return entries.findTop100ByStatusOrderByPostedOutOnDescIdDesc(Status.OUT);
    }

    @Transactional(readOnly = true)
    public Optional<OfficerEntry> find(Long id) {
        return entries.findById(id);
    }

    @Transactional(readOnly = true)
    public OfficerRollMeta meta() {
        return metas.findById(1L).orElseGet(OfficerRollMeta::new);
    }

    /** Auth (set on the page) and Held (officers of the POSTED section) for Lt Col, Maj, Capt, Lt and the total. */
    @Transactional(readOnly = true)
    public List<StateCell> state() {
        OfficerRollMeta m = meta();
        Map<String, Integer> held = new HashMap<>();
        for (OfficerEntry o : entries.findByStatusOrderBySeqAscIdAsc(Status.ACTIVE)) {
            if (o.getSection() == Section.POSTED) held.merge(o.getRankCode(), 1, Integer::sum);
        }
        int[] auth = {nz(m.getAuthLtCol()), nz(m.getAuthMaj()), nz(m.getAuthCapt()), nz(m.getAuthLt())};
        List<StateCell> out = new ArrayList<>();
        int ta = 0, th = 0;
        for (int i = 0; i < STATE_RANKS.size(); i++) {
            String r = STATE_RANKS.get(i);
            int h = held.getOrDefault(r, 0);
            out.add(new StateCell(r, rankEn(r), auth[i], h));
            ta += auth[i];
            th += h;
        }
        out.add(new StateCell("TOTAL", "Total", ta, th));
        return out;
    }

    /** The latest change to the roll (হালনাগাদের তারিখ). */
    @Transactional(readOnly = true)
    public LocalDateTime lastUpdated() {
        LocalDateTime last = meta().getUpdatedAt();
        for (OfficerEntry o : entries.findAll()) {
            if (o.getUpdatedAt() != null && (last == null || o.getUpdatedAt().isAfter(last))) last = o.getUpdatedAt();
        }
        return last;
    }

    /** Adds (id null) or changes an officer. position: 1-based place in the section (null = keep / at the end). */
    @Transactional
    public String save(Long id, Section section, String baNo, String rankCode, String nameBn, String nameEn, LocalDate joinedOn,
                       String mobile, String course, String appointment, Integer position, String userName) {
        String ba = clean(baNo);
        if (ba == null) return "Give the BA no.";
        ba = ba.toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
        ba = latin(ba);
        if (!ba.startsWith("BA-") && ba.matches("\\d+")) ba = "BA-" + ba;
        if (ba.length() > 20) return "The BA no can be at most 20 characters.";
        if (RANKS.stream().noneMatch(r -> r[0].equals(rankCode))) return "Choose the rank.";
        if (clean(nameBn) == null && clean(nameEn) == null) return "Give the name.";
        if (len(nameBn) > 200 || len(nameEn) > 200) return "A name can be at most 200 characters.";
        if (len(mobile) > 100 || len(course) > 100) return "Mobile and course can be at most 100 characters.";
        if (len(appointment) > 300) return "The appointment can be at most 300 characters.";
        if (entries.existsByBaNoIgnoreCaseAndStatusAndIdNot(ba, Status.ACTIVE, id == null ? -1L : id)) return ba + " is already in the list.";

        OfficerEntry o = id == null ? new OfficerEntry() : entries.findById(id).orElse(null);
        if (o == null) return "Officer not found.";
        boolean moved = o.getId() == null || o.getSection() != section;
        o.setSection(section == null ? Section.POSTED : section);
        o.setBaNo(ba);
        o.setRankCode(rankCode);
        o.setNameBn(clean(nameBn));
        o.setNameEn(clean(nameEn));
        o.setJoinedOn(joinedOn);
        o.setMobile(clean(mobile));
        o.setCourse(clean(course));
        o.setAppointment(clean(appointment));
        o.setStatus(Status.ACTIVE);
        o.setUpdatedAt(LocalDateTime.now());
        o.setUpdatedByName(userName);
        if (moved) o.setSeq(Integer.MAX_VALUE / 2);
        entries.save(o);
        place(o, position);
        return null;
    }

    @Transactional
    public String move(Long id, int delta) {
        OfficerEntry o = entries.findById(id).orElse(null);
        if (o == null || o.getStatus() != Status.ACTIVE) return "Officer not found.";
        List<OfficerEntry> list = section(o.getSection());
        place(o, list.indexOf(o) + 1 + (delta < 0 ? -1 : 1));
        return null;
    }

    /** Posted out: leaves the roll and is kept in the posted-out list. */
    @Transactional
    public String postOut(Long id, LocalDate on, String note, String userName) {
        OfficerEntry o = entries.findById(id).orElse(null);
        if (o == null || o.getStatus() != Status.ACTIVE) return "Officer not found.";
        if (len(note) > 300) return "The note can be at most 300 characters.";
        Section s = o.getSection();
        o.setStatus(Status.OUT);
        o.setPostedOutOn(on == null ? LocalDate.now() : on);
        o.setOutNote(clean(note));
        o.setUpdatedAt(LocalDateTime.now());
        o.setUpdatedByName(userName);
        entries.save(o);
        renumber(section(s));
        return null;
    }

    /** Brings a posted-out officer back to the end of their section. */
    @Transactional
    public String restore(Long id, String userName) {
        OfficerEntry o = entries.findById(id).orElse(null);
        if (o == null || o.getStatus() != Status.OUT) return "Officer not found.";
        if (entries.existsByBaNoIgnoreCaseAndStatusAndIdNot(o.getBaNo(), Status.ACTIVE, o.getId())) return o.getBaNo() + " is already in the list.";
        o.setStatus(Status.ACTIVE);
        o.setPostedOutOn(null);
        o.setOutNote(null);
        o.setSeq(Integer.MAX_VALUE / 2);
        o.setUpdatedAt(LocalDateTime.now());
        o.setUpdatedByName(userName);
        entries.save(o);
        place(o, null);
        return null;
    }

    /** Removes an officer for good (a wrong entry). */
    @Transactional
    public String delete(Long id) {
        OfficerEntry o = entries.findById(id).orElse(null);
        if (o == null) return "Officer not found.";
        Section s = o.getSection();
        boolean active = o.getStatus() == Status.ACTIVE;
        entries.delete(o);
        if (active) renumber(section(s));
        return null;
    }

    @Transactional
    public String saveMeta(String attachedTitle, Integer ltCol, Integer maj, Integer capt, Integer lt, String userName) {
        for (Integer v : new Integer[]{ltCol, maj, capt, lt}) if (v != null && (v < 0 || v > 999)) return "Auth must be between 0 and 999.";
        if (len(attachedTitle) > 300) return "The title can be at most 300 characters.";
        OfficerRollMeta m = meta();
        m.setId(1L);
        m.setAttachedTitle(clean(attachedTitle));
        m.setAuthLtCol(ltCol);
        m.setAuthMaj(maj);
        m.setAuthCapt(capt);
        m.setAuthLt(lt);
        m.setUpdatedAt(LocalDateTime.now());
        m.setUpdatedByName(userName);
        metas.save(m);
        return null;
    }

    // ---------------------------------------------------------------- labels

    public static String rankBn(String code) {
        return RANKS.stream().filter(r -> r[0].equals(code)).map(r -> r[1]).findFirst().orElse(code);
    }

    public static String rankEn(String code) {
        return RANKS.stream().filter(r -> r[0].equals(code)).map(r -> r[2]).findFirst().orElse(code);
    }

    /** বিএ-১২৩৪৫ */
    public static String baBn(String ba) {
        return ba == null ? "" : DailyOrderService.bn(ba.replace("BA-", "বিএ-"));
    }

    /** ০৫-০২-২০২৫ */
    public static String dateBn(LocalDate d) {
        return d == null ? "" : DailyOrderService.bn(String.format("%02d-%02d-%d", d.getDayOfMonth(), d.getMonthValue(), d.getYear()));
    }

    /** A number in Bangla digits (for the page's ক্রমিক). */
    public String num(int n) {
        return DailyOrderService.bn(String.valueOf(n));
    }

    /** ০৬-১২-২০২৬ for the last-updated time. */
    public String dateTimeBn(LocalDateTime t) {
        return t == null ? "" : dateBn(t.toLocalDate());
    }

    // ---------------------------------------------------------------- helpers

    private List<OfficerEntry> section(Section s) {
        return new ArrayList<>(entries.findByStatusOrderBySeqAscIdAsc(Status.ACTIVE).stream().filter(o -> o.getSection() == s).toList());
    }

    /** Puts the officer at a 1-based place in its section (null = where it is) and numbers the section 1, 2, 3 ... */
    private void place(OfficerEntry o, Integer position) {
        List<OfficerEntry> list = section(o.getSection());
        if (position != null) {
            list.removeIf(x -> x.getId().equals(o.getId()));
            list.add(Math.max(0, Math.min(list.size(), position - 1)), o);
        }
        renumber(list);
    }

    private void renumber(List<OfficerEntry> list) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getSeq() != i + 1) {
                list.get(i).setSeq(i + 1);
                entries.save(list.get(i));
            }
        }
    }

    private static String latin(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) b.append(c >= '০' && c <= '৯' ? (char) ('0' + (c - '০')) : c);
        return b.toString().replace("বিএ-", "BA-");
    }

    private static int nz(Integer v) { return v == null ? 0 : v; }

    private static int len(String s) { return s == null ? 0 : s.trim().length(); }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("[ \\t]+", " ").trim();
        return t.isEmpty() ? null : t;
    }
}
