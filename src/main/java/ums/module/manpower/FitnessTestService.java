package ums.module.manpower;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.module.manpower.FitnessTest.Result;
import ums.module.manpower.FitnessTest.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * IPFT and RET state (Manpower State > IPFT / RET): each member's result in IPFT 1st and 2nd bi-annual and in RET, by
 * year. Everyone with Manpower access sees it; the Trg Clk, CSM, BSM, SuperAdmin and Admin enter the results. A member's
 * own results are also on their biodata (ManpowerController.member).
 */
@Service
public class FitnessTestService {

    /** Roles that enter and change the results. */
    public static final Set<String> EDITOR_ROLES = Set.of("SUPERADMIN", "ADMIN", "TRG_CLK", "CSM", "BSM");
    public static final int MAX_REMARK = 100;
    /** Years offered on the page: this year and the years before it. */
    private static final int YEARS_BACK = 5;

    @Autowired
    private FitnessTestRepository repo;
    @Autowired
    private ManpowerService manpower;
    @Autowired
    private AuthUserRepository users;

    /** Counts of one coy (or the whole unit) in one test. */
    public record Counts(int pass, int fail, int excused, int notEntered) {
        public int getTotal() { return pass + fail + excused + notEntered; }
    }

    /** One coy's members with their result in the test. */
    public record CoyBoard(String key, String label, List<ManpowerService.Member> members, Counts counts) { }

    public record Board(int year, Test test, List<CoyBoard> coys, Counts total, Map<Long, FitnessTest> results) { }

    /** One year of a member's record: the result of each test, or null when not entered. */
    public record YearRow(int year, FitnessTest ipft1, FitnessTest ipft2, FitnessTest ret) { }

    public boolean canCurrentUserEdit() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        for (GrantedAuthority a : auth.getAuthorities()) {
            String name = a.getAuthority().startsWith("ROLE_") ? a.getAuthority().substring(5) : a.getAuthority();
            if (EDITOR_ROLES.contains(name)) return true;
        }
        return false;
    }

    public List<Integer> years() {
        int now = LocalDate.now().getYear();
        List<Integer> out = new ArrayList<>();
        for (int y = now; y >= now - YEARS_BACK; y--) out.add(y);
        return out;
    }

    /** Every member coy-wise (Manpower State order) with their result in the test of the year. */
    @Transactional(readOnly = true)
    public Board board(int year, Test test) {
        Map<Long, FitnessTest> results = new HashMap<>();
        for (FitnessTest t : repo.findByYearAndTest(year, test)) results.put(t.getUserId(), t);
        List<CoyBoard> coys = new ArrayList<>();
        int[] all = new int[4];
        for (ManpowerService.CoyGroup g : manpower.state().coys()) {
            int[] c = new int[4];
            for (ManpowerService.Member m : g.members()) {
                FitnessTest t = results.get(m.userId());
                int i = t == null ? 3 : t.getResult().ordinal();
                c[i]++;
                all[i]++;
            }
            coys.add(new CoyBoard(g.key(), g.label(), g.members(), new Counts(c[0], c[1], c[2], c[3])));
        }
        return new Board(year, test, coys, new Counts(all[0], all[1], all[2], all[3]), results);
    }

    /** A member's results by year, latest first. */
    @Transactional(readOnly = true)
    public List<YearRow> history(Long userId) {
        Map<Integer, FitnessTest[]> byYear = new TreeMap<>(Comparator.reverseOrder());
        for (FitnessTest t : repo.findByUserIdOrderByYearDesc(userId)) {
            byYear.computeIfAbsent(t.getYear(), y -> new FitnessTest[3])[t.getTest().ordinal()] = t;
        }
        List<YearRow> out = new ArrayList<>();
        byYear.forEach((y, a) -> out.add(new YearRow(y, a[0], a[1], a[2])));
        return out;
    }

    /**
     * Saves the results of the members on the form for the test of the year: a blank result removes the entry.
     * Returns the number of changed entries, or -1 when the user may not enter results.
     */
    @Transactional
    public int save(int year, Test test, Map<Long, String> resultByUser, Map<Long, String> remarkByUser) {
        if (!canCurrentUserEdit() || test == null || !years().contains(year)) return -1;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        AuthUser me = users.findByUsername(auth.getName());
        Long by = me == null ? null : me.getId();
        int changed = 0;
        for (Map.Entry<Long, String> e : resultByUser.entrySet()) {
            Long userId = e.getKey();
            Result result = parse(e.getValue());
            String remark = clean(remarkByUser.get(userId));
            Optional<FitnessTest> old = repo.findByUserIdAndYearAndTest(userId, year, test);
            if (result == null) {
                if (old.isPresent()) {
                    repo.delete(old.get());
                    changed++;
                }
                continue;
            }
            if (!users.existsById(userId)) continue;
            FitnessTest t = old.orElseGet(FitnessTest::new);
            if (old.isPresent() && t.getResult() == result && Objects.equals(t.getRemark(), remark)) continue;
            t.setUserId(userId);
            t.setYear(year);
            t.setTest(test);
            t.setResult(result);
            t.setRemark(remark);
            t.setUpdatedBy(by);
            t.setUpdatedAt(LocalDateTime.now());
            repo.save(t);
            changed++;
        }
        return changed;
    }

    private static Result parse(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Result.valueOf(value.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String clean(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.isEmpty()) return null;
        return s.length() > MAX_REMARK ? s.substring(0, MAX_REMARK) : s;
    }
}
