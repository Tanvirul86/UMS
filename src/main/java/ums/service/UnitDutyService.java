package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.UnitDuty;
import ums.repo.UnitDutyRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Day-wise unit duty personnel, posted on the Unit Duty page and shown on the dashboard. */
@Service
public class UnitDutyService {

    public static final int MAX_NAME = 100;

    @Autowired
    private UnitDutyRepository repository;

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
