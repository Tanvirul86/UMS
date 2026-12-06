package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import ums.model.SigEqptItem;
import ums.model.SigEqptState;
import ums.repo.SigEqptItemRepository;
import ums.repo.SigEqptStateRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * State of signal equipment (Sig Eqpt), kept as data instead of a PDF: three tables (Radio Set, Exch, Line &amp;
 * Generator) with Auth / Held per line; Dfc and Sur are worked out. Every save also keeps a dated copy (history).
 */
@Service
public class SigEqptService {

    /** Section key and title, in page order. */
    public static final List<String[]> SECTIONS = List.of(
            new String[]{"radio", "STATE OF SIG EQPT (Radio Set)"},
            new String[]{"exch", "STATE OF SIG EQPT (EXCH)"},
            new String[]{"line", "STATE OF SIG EQPT (LINE & GENERATOR)"});
    public static final int MAX_ITEMS = 300;
    private static final BigDecimal MAX_QTY = new BigDecimal("999999");

    @Autowired
    private SigEqptItemRepository items;
    @Autowired
    private SigEqptStateRepository states;

    /** One table line as shown: group cells (Auth, total Held, Dfc, Sur) only on the group's first line, with rowspan. */
    public record Row(int ser, SigEqptItem item, boolean first, int span, boolean grouped,
                      String auth, String groupHeld, String held, String dfc, String sur) { }

    public record Section(String key, String title, List<Row> rows, boolean hasGroups) { }

    @Transactional(readOnly = true)
    public List<SigEqptItem> live() {
        return sortBySection(items.findByStateIdIsNullOrderBySectionAscSeqAsc());
    }

    @Transactional(readOnly = true)
    public List<Section> view(Long stateId) {
        List<SigEqptItem> list = stateId == null ? items.findByStateIdIsNullOrderBySectionAscSeqAsc()
                : items.findByStateIdOrderBySectionAscSeqAsc(stateId);
        return sections(list);
    }

    @Transactional(readOnly = true)
    public List<SigEqptState> history() {
        return states.findTop60ByOrderBySavedAtDescIdDesc();
    }

    @Transactional(readOnly = true)
    public Optional<SigEqptState> state(Long id) {
        return states.findById(id);
    }

    /** The last save (who / when), or empty when nothing was saved yet. */
    @Transactional(readOnly = true)
    public Optional<SigEqptState> lastSaved() {
        return states.findTop60ByOrderBySavedAtDescIdDesc().stream().findFirst();
    }

    /** Reads the edit form (per section: name, unit, grp, auth, held, mark, rmk arrays, in table order). */
    public List<SigEqptItem> fromForm(MultiValueMap<String, String> form) {
        List<SigEqptItem> out = new ArrayList<>();
        for (String[] sec : SECTIONS) {
            String k = sec[0];
            List<String> names = list(form, k + ".name");
            for (int i = 0; i < names.size(); i++) {
                SigEqptItem it = new SigEqptItem();
                it.setSection(k);
                it.setSeq(i);
                it.setNomenclature(clean(names.get(i)));
                it.setUnit(clean(at(form, k + ".unit", i)));
                String g = clean(at(form, k + ".grp", i));
                it.setGroupCode(g == null ? null : g.toUpperCase(Locale.ROOT));
                it.setAuth(qtyOrNull(at(form, k + ".auth", i)));
                it.setHeld(qtyOrNull(at(form, k + ".held", i)));
                it.setHeldMark("*".equals(clean(at(form, k + ".mark", i))));
                it.setRmk(clean(at(form, k + ".rmk", i)));
                // keep what was typed for the error page
                it.setId(null);
                out.add(it);
            }
        }
        return out;
    }

    /** Checks the form's numbers; returns an error or null. */
    public String check(MultiValueMap<String, String> form) {
        for (String[] sec : SECTIONS) {
            String k = sec[0];
            List<String> names = list(form, k + ".name");
            for (int i = 0; i < names.size(); i++) {
                String name = clean(names.get(i));
                for (String f : new String[]{"auth", "held"}) {
                    String raw = clean(at(form, k + "." + f, i));
                    if (raw == null || raw.equals("-")) continue;
                    BigDecimal v = qty(raw);
                    if (v == null || v.signum() < 0 || v.compareTo(MAX_QTY) > 0) {
                        return "\"" + raw + "\" is not a number (" + (name == null ? "line " + (i + 1) : name) + ", " + f + ").";
                    }
                }
            }
        }
        return null;
    }

    /** Replaces the live state with the form's lines and keeps a dated copy. Returns an error or null. */
    @Transactional
    public String save(MultiValueMap<String, String> form, String userName) {
        String error = check(form);
        if (error != null) return error;
        List<SigEqptItem> list = fromForm(form);
        list.removeIf(it -> it.getNomenclature() == null);
        if (list.size() > MAX_ITEMS) return "At most " + MAX_ITEMS + " lines.";
        for (SigEqptItem it : list) {
            if (it.getNomenclature().length() > 200) return "A nomenclature can be at most 200 characters.";
            if (it.getRmk() != null && it.getRmk().length() > 300) return "A remark can be at most 300 characters.";
            if (it.getUnit() != null && it.getUnit().length() > 20) return "A/U can be at most 20 characters.";
            if (it.getGroupCode() != null && it.getGroupCode().length() > 10) return "A group can be at most 10 characters.";
        }
        items.deleteLive();
        items.flush();
        Map<String, Integer> seq = new HashMap<>();
        for (SigEqptItem it : list) {
            it.setSeq(seq.merge(it.getSection(), 1, Integer::sum));
            it.setStateId(null);
            items.save(it);
        }
        SigEqptState state = new SigEqptState();
        state.setSavedAt(LocalDateTime.now());
        state.setSavedByName(userName);
        state.setItemCount(list.size());
        states.save(state);
        for (SigEqptItem it : list) {
            SigEqptItem copy = new SigEqptItem();
            copy.setStateId(state.getId());
            copy.setSection(it.getSection());
            copy.setSeq(it.getSeq());
            copy.setNomenclature(it.getNomenclature());
            copy.setUnit(it.getUnit());
            copy.setGroupCode(it.getGroupCode());
            copy.setAuth(it.getAuth());
            copy.setHeld(it.getHeld());
            copy.setHeldMark(it.isHeldMark());
            copy.setRmk(it.getRmk());
            items.save(copy);
        }
        return null;
    }

    // ---------------------------------------------------------------- view rows

    /** Builds the tables: Ser 1..n per section; group lines share Auth / Dfc / Sur (from the group's total Held). */
    public static List<Section> sections(List<SigEqptItem> all) {
        List<Section> out = new ArrayList<>();
        for (String[] sec : SECTIONS) {
            List<SigEqptItem> list = new ArrayList<>();
            for (SigEqptItem it : all) if (sec[0].equals(it.getSection())) list.add(it);
            list.sort(Comparator.comparingInt(SigEqptItem::getSeq));
            List<Row> rows = new ArrayList<>();
            boolean hasGroups = false;
            int i = 0;
            while (i < list.size()) {
                SigEqptItem it = list.get(i);
                String g = it.getGroupCode();
                int j = i + 1;
                if (g != null) while (j < list.size() && g.equals(list.get(j).getGroupCode())) j++;
                int span = j - i;
                if (span > 1) hasGroups = true;
                BigDecimal auth = null, held = BigDecimal.ZERO;
                for (int k = i; k < j; k++) {
                    if (auth == null && list.get(k).getAuth() != null) auth = list.get(k).getAuth();
                    if (list.get(k).getHeld() != null) held = held.add(list.get(k).getHeld());
                }
                // lengths (KM) are written with 3 decimals, as on the paper (9.000)
                boolean km = false;
                for (int k = i; k < j; k++) km |= "KM".equalsIgnoreCase(list.get(k).getUnit());
                BigDecimal a = auth == null ? BigDecimal.ZERO : auth;
                BigDecimal diff = a.subtract(held);
                String dfc = diff.signum() > 0 ? fmt(diff, km) : "-";
                String sur = diff.signum() < 0 ? fmt(diff.negate(), km) : "-";
                for (int k = i; k < j; k++) {
                    SigEqptItem x = list.get(k);
                    String h = (x.isHeldMark() ? "*" : "") + fmt(x.getHeld(), km);
                    rows.add(new Row(k + 1, x, k == i, span, span > 1, fmt(auth, false), span > 1 ? fmt(held, km) : null, h, dfc, sur));
                }
                i = j;
            }
            out.add(new Section(sec[0], sec[1], rows, hasGroups));
        }
        return out;
    }

    /** "-" for none / 0; whole numbers as 2 digits (08); others with 3 decimals (9.000), as on the paper form. */
    public static String fmt(BigDecimal v) {
        return fmt(v, false);
    }

    /** As fmt; decimals = always 3 decimals (lengths in KM). */
    public static String fmt(BigDecimal v, boolean decimals) {
        if (v == null || v.signum() == 0) return "-";
        if (decimals) return v.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString();
        BigDecimal s = v.stripTrailingZeros();
        if (s.scale() <= 0) return String.format("%02d", s.longValueExact());
        return v.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    /** Value for an edit box: blank for none, plain number otherwise. */
    public static String input(BigDecimal v) {
        if (v == null) return "";
        BigDecimal s = v.stripTrailingZeros();
        return s.scale() <= 0 ? s.toBigInteger().toString() : s.toPlainString();
    }

    private static List<SigEqptItem> sortBySection(List<SigEqptItem> list) {
        List<String> order = SECTIONS.stream().map(s -> s[0]).toList();
        List<SigEqptItem> copy = new ArrayList<>(list);
        copy.sort(Comparator.comparingInt((SigEqptItem i) -> order.indexOf(i.getSection())).thenComparingInt(SigEqptItem::getSeq));
        return copy;
    }

    private static BigDecimal qtyOrNull(String raw) {
        String t = clean(raw);
        if (t == null || t.equals("-")) return null;
        BigDecimal v = qty(t);
        return v == null || v.signum() == 0 ? null : v;
    }

    private static BigDecimal qty(String raw) {
        try {
            return new BigDecimal(raw.replace(",", "").trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static List<String> list(MultiValueMap<String, String> form, String key) {
        List<String> v = form.get(key);
        return v == null ? List.of() : v;
    }

    private static String at(MultiValueMap<String, String> form, String key, int i) {
        List<String> v = form.get(key);
        return v == null || i >= v.size() ? null : v.get(i);
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? null : t;
    }
}
