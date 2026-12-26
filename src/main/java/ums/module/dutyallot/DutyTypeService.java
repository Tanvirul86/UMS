package ums.module.dutyallot;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.paradestate.ParadeEntryRepository;
import ums.module.paradestate.ParadeLayout;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Duties added on the Duty Allot page beside the parade state's own duty rows. They are allotted like the others and
 * get a row at the end of the parade state's duty rows (ParadeLayout.setAddedDuties). A duty can be deleted only while
 * nobody has been allotted to it and no parade state has a number in its row, so old records never change.
 */
@Service
public class DutyTypeService {

    public static final int MAX_LABEL = 100;

    @Autowired
    private DutyTypeRepository types;
    @Autowired
    private DutyAssignmentRepository assignments;
    @Autowired
    private DutyRequirementRepository requirements;
    @Autowired
    private DutyHolderRepository holders;
    @Autowired
    private ParadeEntryRepository paradeEntries;

    @PostConstruct
    void load() {
        publish();
    }

    public List<DutyType> all() {
        return types.findAllByOrderByIdAsc();
    }

    public Optional<DutyType> byKey(String key) {
        if (!ParadeLayout.isAddedDuty(key)) return Optional.empty();
        return types.findById(Long.valueOf(key.substring(DutyType.KEY_PREFIX.length())));
    }

    /** The new duty's key, or the error (key null). */
    public record Added(String key, String error) { }

    @Transactional
    public Added add(String label, String byName) {
        String clean = clean(label);
        String error = check(clean, null);
        if (error != null) return new Added(null, error);
        DutyType t = new DutyType();
        t.setLabel(clean);
        t.setCreatedBy(byName);
        t.setCreatedAt(LocalDateTime.now());
        t = types.save(t);
        publish();
        return new Added(t.getKey(), null);
    }

    /** Renames an added duty (its allotments and parade state numbers stay). Returns an error or null. */
    @Transactional
    public String rename(String key, String label) {
        DutyType t = byKey(key).orElse(null);
        if (t == null) return "Only a duty added on this page can be renamed.";
        String clean = clean(label);
        String error = check(clean, key);
        if (error != null) return error;
        t.setLabel(clean);
        types.save(t);
        publish();
        return null;
    }

    /** Deletes an added duty that was never used, with its requirement. Returns an error or null. */
    @Transactional
    public String delete(String key) {
        DutyType t = byKey(key).orElse(null);
        if (t == null) return "Only a duty added on this page can be deleted.";
        if (assignments.existsByDutyKey(key))
            return "\"" + t.getLabel() + "\" has been allotted already, so it stays in the records. Rename it, or set its requirement to 0 to stop allotting it.";
        if (paradeEntries.existsByRowKey(key))
            return "\"" + t.getLabel() + "\" has numbers in a parade state, so it stays. Set its requirement to 0 to stop allotting it.";
        requirements.deleteAll(requirements.findAll().stream().filter(r -> r.getDutyKey().equals(key)).toList());
        holders.deleteAll(holders.findByDutyKeyOrderBySinceAscIdAsc(key));
        types.delete(t);
        publish();
        return null;
    }

    private String check(String label, String ownKey) {
        if (label == null) return "Write the name of the duty.";
        if (label.length() > MAX_LABEL) return "The name can be at most " + MAX_LABEL + " characters.";
        String lower = label.toLowerCase(Locale.ROOT);
        boolean taken = DutyAllotService.duties().stream()
                .anyMatch(r -> !r.key().equals(ownKey) && r.label().trim().toLowerCase(Locale.ROOT).equals(lower));
        return taken ? "There is a duty named \"" + label + "\" already." : null;
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    private void publish() {
        Map<String, String> map = new LinkedHashMap<>();
        for (DutyType t : types.findAllByOrderByIdAsc()) map.put(t.getKey(), t.getLabel());
        ParadeLayout.setAddedDuties(map);
    }
}
