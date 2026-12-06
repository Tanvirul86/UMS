package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.UnitStrength;
import ums.repo.UnitStrengthRepository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Unit Strength by category for the battalion and each company / section (dashboard card + edit page). */
@Service
public class UnitStrengthService {

    /** Key -> label, in the order of the dashboard filter. "bn" is the whole battalion. */
    public static final Map<String, String> UNITS = new LinkedHashMap<>();
    static {
        UNITS.put("bn", "Battalion (All)");
        UNITS.put("radio", "Radio Coy");
        UNITS.put("op", "Op Coy");
        UNITS.put("hq", "HQ Coy");
        UNITS.put("eme", "EME Section");
    }
    /** Category keys in legend order (form field names: "<unit>.<category>"). */
    public static final String[] CATEGORIES = {"officers", "jcos", "ors", "nce", "ncu"};
    public static final long MAX = 100000;

    @Autowired
    private UnitStrengthRepository repository;

    /** Stored rows by key; a missing key is "not set". */
    @Transactional(readOnly = true)
    public Map<String, UnitStrength> all() {
        Map<String, UnitStrength> byKey = new LinkedHashMap<>();
        repository.findAll().forEach(s -> byKey.put(s.getUnitKey(), s));
        return byKey;
    }

    /**
     * Saves the numbers from the form (field "<unit>.<category>"). A company whose boxes are all empty is removed
     * ("not set"); the battalion always needs numbers. Returns an error or null.
     */
    @Transactional
    public String save(Map<String, String> form, Long userId, String userName) {
        Map<String, long[]> parsed = new LinkedHashMap<>();
        for (Map.Entry<String, String> unit : UNITS.entrySet()) {
            long[] counts = new long[CATEGORIES.length];
            boolean any = false;
            for (int i = 0; i < CATEGORIES.length; i++) {
                String raw = form.get(unit.getKey() + "." + CATEGORIES[i]);
                raw = raw == null ? "" : raw.trim();
                if (raw.isEmpty()) continue;
                any = true;
                try {
                    counts[i] = Long.parseLong(raw);
                } catch (NumberFormatException ex) {
                    return unit.getValue() + ": \"" + raw + "\" is not a whole number.";
                }
                if (counts[i] < 0 || counts[i] > MAX) return unit.getValue() + ": numbers must be between 0 and " + MAX + ".";
            }
            if (!any && "bn".equals(unit.getKey())) return "Enter the battalion's numbers.";
            parsed.put(unit.getKey(), any ? counts : null);
        }
        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<String, long[]> e : parsed.entrySet()) {
            long[] c = e.getValue();
            if (c == null) {
                repository.findById(e.getKey()).ifPresent(repository::delete);
                continue;
            }
            UnitStrength s = repository.findById(e.getKey()).orElseGet(UnitStrength::new);
            s.setUnitKey(e.getKey());
            s.setOfficers(c[0]);
            s.setJcos(c[1]);
            s.setOrs(c[2]);
            s.setNce(c[3]);
            s.setNcu(c[4]);
            s.setUpdatedBy(userId);
            s.setUpdatedByName(userName);
            s.setUpdatedAt(now);
            repository.save(s);
        }
        return null;
    }
}
