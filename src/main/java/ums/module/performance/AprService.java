package ums.module.performance;

import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.master.Rank;
import ums.master.RankRepository;
import ums.module.manpower.MemberInfo;
import ums.module.manpower.MemberInfoRepository;
import ums.module.task.TaskPerformanceService;
import ums.module.task.UnitTaskService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.task.UnitTask.Category;

import java.util.*;

/**
 * APR (annual performance report) grades of every member, year by year, as imported from the master sheet
 * (MasterSheetService). Shown on the Performance page (APR tab) with filters; not on the dashboard and not counted in
 * the overall rating.
 */
@Service
public class AprService {

    /** Grades, best first: the grade filter and the colours. Other values in the sheet are shown as written. */
    public static final List<String> GRADES = List.of("OUTSTANDING", "HIGH AVERAGE", "ABOVE AVERAGE", "AVERAGE",
            "BELOW AVERAGE", "NOT APPEARED");

    /** One member with a rank; grades by year. group: Offr / JCO / NCO / Snk / NC. */
    public record Row(Long userId, String armyNo, String name, String rank, int rankOrder, String group, String coy,
                      Map<Integer, String> grades) {
        /** Words to search in, lower case. */
        public String getSearch() {
            return (armyNo + " " + rank + " " + name).toLowerCase(Locale.ROOT);
        }
    }

    /** Rows in rank order, and the APR years found (latest first). */
    public record Table(List<Row> rows, List<Integer> years, List<String> ranks) { }

    @Autowired
    private AuthUserRepository users;
    @Autowired
    private RankRepository ranks;
    @Autowired
    private MemberInfoRepository infos;
    @Autowired
    private MemberAprRepository aprs;

    @Transactional(readOnly = true)
    public Table table() {
        Map<Long, Rank> rankById = new HashMap<>();
        ranks.findAll().forEach(r -> rankById.put(r.getId(), r));
        Map<Long, MemberInfo> info = new HashMap<>();
        infos.findAll().forEach(i -> info.put(i.getUserId(), i));
        Map<Long, Map<Integer, String>> grades = new HashMap<>();
        TreeSet<Integer> years = new TreeSet<>(Comparator.reverseOrder());
        for (MemberApr a : aprs.findAll()) {
            grades.computeIfAbsent(a.getUserId(), k -> new HashMap<>()).put(a.getYear(), a.getGrade());
            years.add(a.getYear());
        }
        List<Row> rows = new ArrayList<>();
        for (AuthUser u : users.findByEnabledTrue()) {
            Rank r = u.getRankId() == null ? null : rankById.get(u.getRankId());
            if (r == null) continue;
            String group = UnitTaskService.category(r) == Category.OFFICER ? "Offr"
                    : Optional.ofNullable(TaskPerformanceService.group(r)).map(TaskPerformanceService.Group::getLabel).orElse(null);
            if (group == null) continue;
            String rank = r.getShortName() != null && !r.getShortName().isBlank() ? r.getShortName().trim() : r.getEnName();
            MemberInfo mi = info.get(u.getId());
            rows.add(new Row(u.getId(), u.getUsername(), u.getFullName() == null ? "" : u.getFullName(), rank, order(r), group,
                    mi == null ? null : mi.getCoy(), grades.getOrDefault(u.getId(), Map.of())));
        }
        rows.sort(Comparator.comparingInt(Row::rankOrder).thenComparing(Row::name, String.CASE_INSENSITIVE_ORDER));
        List<String> rankList = new ArrayList<>();
        for (Row row : rows) if (!rankList.contains(row.rank())) rankList.add(row.rank());
        return new Table(rows, new ArrayList<>(years), rankList);
    }

    private static int order(Rank r) {
        try {
            return r.getPriority() == null ? 999 : Integer.parseInt(r.getPriority().trim());
        } catch (NumberFormatException e) {
            return 999;
        }
    }
}
