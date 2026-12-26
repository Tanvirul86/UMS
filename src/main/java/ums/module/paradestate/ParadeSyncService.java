package ums.module.paradestate;

import ums.module.dutyallot.DutyAllotService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.dutyallot.DutyAllotService.ParadeFill;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the parade state in step with the duty allotment: the duty rows come from the day's allotment, the leave rows
 * from approved leave and প্যারেডে হাজির is what is left of the Manpower State's held strength. The other rows
 * (morning sick, course, hospital, added rows ...) stay as they were typed.
 */
@Service
public class ParadeSyncService {

    private static final Logger LOG = LoggerFactory.getLogger(ParadeSyncService.class);

    @Autowired
    private DutyAllotService dutyAllotService;
    @Autowired
    private ParadeStateService paradeStateService;

    /** Puts the day's duty allotment, approved leave and the rest of the held strength into the values ("row|col"). */
    @Transactional(readOnly = true)
    public ParadeFill apply(LocalDate day, Map<String, String> values) {
        ParadeFill f = dutyAllotService.paradeFill(day);
        Set<String> leaveRows = DutyAllotService.leaveRows();
        boolean useDuty = f.allotted() > 0; // without an allotment the duty rows stay as they were
        values.keySet().removeIf(k -> {
            String row = k.substring(0, k.indexOf('|'));
            return leaveRows.contains(row) || (useDuty && row.startsWith("d_"));
        });
        if (useDuty) f.duty().forEach((k, v) -> values.put(k, String.valueOf(v)));
        f.absent().forEach((k, v) -> values.put(k, String.valueOf(v)));
        for (ParadeLayout.Column c : ParadeLayout.COLUMNS) {
            int held = f.held().getOrDefault(c.key(), 0);
            if (held == 0) continue; // nobody of this column in the Manpower State: left as it was
            int others = 0;
            for (Map.Entry<String, String> e : values.entrySet()) {
                String[] k = e.getKey().split("\\|");
                if (k[1].equals(c.key()) && !k[0].equals("parade")) others += Integer.parseInt(e.getValue());
            }
            int parade = held - others;
            if (parade > 0) values.put("parade|" + c.key(), String.valueOf(parade));
            else values.remove("parade|" + c.key());
        }
        return f;
    }

    /**
     * Updates a reported date's parade state from the duty allotment, when its numbers change. A date not reported
     * yet is left alone: it is reported from the update page, which starts it from the last reported day and fills
     * it the same way, for someone to check. Returns whether it saved.
     */
    @Transactional
    public boolean sync(LocalDate date, String byName) {
        if (date == null || paradeStateService.report(date).isEmpty()) return false;
        LocalDate source = date;
        Map<String, String> values = new HashMap<>();
        paradeStateService.values(source).forEach((k, v) -> values.put(k, String.valueOf(v)));
        Map<String, String> before = new HashMap<>(values);
        apply(date, values);
        if (values.equals(before)) return false;
        Map<String, String> form = new HashMap<>();
        values.forEach((k, v) -> {
            String[] p = k.split("\\|");
            form.put("v." + p[0] + "." + p[1], v);
        });
        paradeStateService.customRows(source).forEach((k, label) -> form.put("x." + k, label));
        String error = paradeStateService.save(date, form, byName);
        if (error != null) {
            LOG.warn("Parade state {} not updated from the duty allotment: {}", date, error);
            return false;
        }
        return true;
    }
}
