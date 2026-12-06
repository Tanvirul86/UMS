package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.DailyOrderDuty;
import ums.model.UnitDuty;
import ums.repo.DailyOrderDutyRepository;
import ums.repo.UnitDutyRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Day-wise unit duty personnel, posted on the Unit Duty page and shown on the dashboard. */
@Service
public class UnitDutyService {

    public static final int MAX_NAME = 100;

    @Autowired
    private UnitDutyRepository repository;
    @Autowired
    private DailyOrderDutyRepository orderDuties;

    /**
     * The duty detailed for the date in the Daily Orders Part-1 (newest order first): category (officer, jco, nco,
     * clk, runner) -> "rank name". Used when the date has no duty set on this page.
     */
    @Transactional(readOnly = true)
    public Map<String, String> fromOrders(LocalDate date) {
        Map<String, String> out = new HashMap<>();
        for (DailyOrderDuty d : orderDuties.findForDate(date)) {
            if (!d.isFilled() || out.containsKey(d.getCategory())) continue;
            String rank = clean(d.getRankLabel()), name = clean(d.getName());
            out.put(d.getCategory(), rank == null ? name : name == null ? rank : rank + " " + name);
        }
        return out;
    }

    /** The last duty set on this page before the date (shown until a new one is set). */
    @Transactional(readOnly = true)
    public Optional<UnitDuty> lastBefore(LocalDate date) {
        return repository.findFirstByDutyDateLessThanOrderByDutyDateDesc(date);
    }

    /** The duty as it would be set from the daily orders (unsaved), or empty when the orders detail none. */
    public Optional<UnitDuty> draftFromOrders(LocalDate date) {
        Map<String, String> m = fromOrders(date);
        if (m.isEmpty()) return Optional.empty();
        UnitDuty d = new UnitDuty();
        d.setOfficer(m.get("officer"));
        d.setJco(m.get("jco"));
        d.setNco(m.get("nco"));
        d.setClk(m.get("clk"));
        d.setRunner(m.get("runner"));
        return Optional.of(d);
    }

    @Transactional(readOnly = true)
    public Optional<UnitDuty> forDate(LocalDate date) {
        return repository.findByDutyDate(date);
    }

    @Transactional(readOnly = true)
    public List<UnitDuty> recent() {
        return repository.findTop30ByOrderByDutyDateDesc();
    }

    /** Saves the duty for the date; when every name is empty the date's duty is removed. Returns an error or null. */
    @Transactional
    public String save(LocalDate date, String officer, String jco, String nco, String clk, String runner,
                       Long userId, String userName) {
        if (date == null) return "Select a date.";
        String[] names = {clean(officer), clean(jco), clean(nco), clean(clk), clean(runner)};
        for (String n : names) {
            if (n != null && n.length() > MAX_NAME) return "A name can be at most " + MAX_NAME + " characters.";
        }
        UnitDuty duty = repository.findByDutyDate(date).orElse(null);
        boolean empty = true;
        for (String n : names) if (n != null) empty = false;
        if (empty) {
            if (duty != null) repository.delete(duty);
            return null;
        }
        if (duty == null) {
            duty = new UnitDuty();
            duty.setDutyDate(date);
        }
        duty.setOfficer(names[0]);
        duty.setJco(names[1]);
        duty.setNco(names[2]);
        duty.setClk(names[3]);
        duty.setRunner(names[4]);
        duty.setUpdatedBy(userId);
        duty.setUpdatedByName(userName);
        duty.setUpdatedAt(LocalDateTime.now());
        repository.save(duty);
        return null;
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? null : t;
    }
}
