package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.MemberInfo;
import ums.model.Rank;
import ums.model.UnitTask.Category;
import ums.model.auth.AuthUser;
import ums.repo.MemberInfoRepository;
import ums.repo.RankRepository;
import ums.repo.auth.AuthUserRepository;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Manpower State: every active member with a rank (officers, JCOs, ORs, NCs), coy-wise, with the counts per coy
 * and rank. Coy and trade are kept in MemberInfo; system and appointment accounts (no rank) are left out.
 */
@Service
public class ManpowerService {

    /** Coy key and label, in page order. */
    public static final List<String[]> COYS = List.of(
            new String[]{"BHQ", "BHQ"}, new String[]{"HQ", "HQ Coy"}, new String[]{"OP", "OP Coy"}, new String[]{"RDO", "Radio Coy"},
            new String[]{"EME", "EME"});
    public static final String NO_COY = "NONE";

    /** Count columns of the state table: key and label (officers and JCOs together, ORs by rank, NCs). */
    public static final List<String[]> COLUMNS = List.of(
            new String[]{"OFFR", "Offr"}, new String[]{"JCO", "JCO"}, new String[]{"Sgt", "Sgt"}, new String[]{"Cpl", "Cpl"},
            new String[]{"Lcpl", "Lcpl"}, new String[]{"Snk", "Snk"}, new String[]{"NC(E)", "NC(E)"}, new String[]{"NC(U)", "NC(U)"});

    @Autowired
    private AuthUserRepository users;
    @Autowired
    private RankRepository ranks;
    @Autowired
    private MemberInfoRepository infos;

    public record Member(Long userId, String armyNo, String rank, int rankOrder, Category category, String column,
                         String trade, String name, String coy) {
        /** Words to search in (army no, rank, trade, name), lower case. */
        public String getSearch() {
            return (armyNo + " " + rank + " " + (trade == null ? "" : trade) + " " + name).toLowerCase(Locale.ROOT);
        }
    }

    /** One coy's members (in rank order) and its counts per COLUMNS key. */
    public record CoyGroup(String key, String label, List<Member> members, Map<String, Integer> counts) {
        public int getTotal() { return members.size(); }
    }

    public record State(List<CoyGroup> coys, Map<String, Integer> totals, int total, List<String> ranks) { }

    @Transactional(readOnly = true)
    public State state() {
        Map<Long, Rank> rankById = new HashMap<>();
        ranks.findAll().forEach(r -> rankById.put(r.getId(), r));
        Map<Long, MemberInfo> info = new HashMap<>();
        infos.findAll().forEach(i -> info.put(i.getUserId(), i));

        List<Member> all = new ArrayList<>();
        for (AuthUser u : users.findByEnabledTrue()) {
            Rank r = u.getRankId() == null ? null : rankById.get(u.getRankId());
            if (r == null) continue; // system / appointment accounts
            Category cat = UnitTaskService.category(r);
            String label = r.getShortName() != null && !r.getShortName().isBlank() ? r.getShortName().trim() : r.getEnName();
            MemberInfo mi = info.get(u.getId());
            String coy = mi == null || mi.getCoy() == null ? NO_COY : mi.getCoy();
            all.add(new Member(u.getId(), u.getUsername(), label, order(r), cat, column(cat, label),
                    mi == null ? null : mi.getTrade(), u.getFullName() == null ? "" : u.getFullName(), coy));
        }
        all.sort(Comparator.comparingInt(Member::rankOrder).thenComparing(Member::name, String.CASE_INSENSITIVE_ORDER));

        List<CoyGroup> groups = new ArrayList<>();
        Map<String, Integer> totals = emptyCounts();
        List<String[]> coys = new ArrayList<>(COYS);
        coys.add(new String[]{NO_COY, "Coy not set"});
        for (String[] c : coys) {
            List<Member> list = all.stream().filter(m -> m.coy().equals(c[0])).toList();
            if (list.isEmpty() && NO_COY.equals(c[0])) continue;
            Map<String, Integer> counts = emptyCounts();
            for (Member m : list) {
                if (m.column() != null) {
                    counts.merge(m.column(), 1, Integer::sum);
                    totals.merge(m.column(), 1, Integer::sum);
                }
            }
            groups.add(new CoyGroup(c[0], c[1], list, counts));
        }
        List<String> rankList = new ArrayList<>();
        for (Member m : all) if (!rankList.contains(m.rank())) rankList.add(m.rank());
        return new State(groups, totals, all.size(), rankList);
    }

    /** Sets a member's coy and trade. Returns an error or null. */
    @Transactional
    public String update(Long userId, String coy, String trade) {
        AuthUser u = users.findById(userId).orElse(null);
        if (u == null) return "Member not found.";
        String c = coy == null || coy.isBlank() ? null : coy.trim().toUpperCase(Locale.ROOT);
        if (c != null && COYS.stream().noneMatch(x -> x[0].equals(c))) return "Unknown coy.";
        String t = trade == null || trade.isBlank() ? null : trade.trim().toUpperCase(Locale.ROOT);
        if (t != null && t.length() > 30) return "The trade can be at most 30 characters.";
        MemberInfo mi = infos.findById(userId).orElseGet(MemberInfo::new);
        mi.setUserId(userId);
        mi.setCoy(c);
        mi.setTrade(t);
        mi.setUpdatedAt(LocalDateTime.now());
        infos.save(mi);
        return null;
    }

    /** "Saved: Snk MD RAHIM (1600000) is in OP Coy." for the page's message. */
    @Transactional(readOnly = true)
    public String describe(Long userId) {
        AuthUser u = users.findById(userId).orElse(null);
        if (u == null) return "Saved.";
        Rank r = u.getRankId() == null ? null : ranks.findById(u.getRankId()).orElse(null);
        String rank = r == null ? "" : (r.getShortName() != null && !r.getShortName().isBlank() ? r.getShortName().trim() : r.getEnName()) + " ";
        String coy = infos.findById(userId).map(MemberInfo::getCoy).orElse(null);
        String label = coy == null ? "Coy not set" : COYS.stream().filter(c -> c[0].equals(coy)).map(c -> c[1]).findFirst().orElse(coy);
        return "Saved: " + rank + u.getFullName() + " (" + u.getUsername() + ") is in " + label + ".";
    }

    private static Map<String, Integer> emptyCounts() {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (String[] c : COLUMNS) m.put(c[0], 0);
        return m;
    }

    private static String column(Category cat, String rank) {
        return switch (cat) {
            case OFFICER -> "OFFR";
            case JCO -> "JCO";
            case NC -> rank.contains("U") ? "NC(U)" : "NC(E)";
            case OR -> switch (rank) {
                case "Sgt" -> "Sgt";
                case "Cpl" -> "Cpl";
                case "Lcpl" -> "Lcpl";
                default -> "Snk";
            };
            default -> null;
        };
    }

    private static int order(Rank r) {
        try {
            return r.getPriority() == null ? 999 : Integer.parseInt(r.getPriority().trim());
        } catch (NumberFormatException e) {
            return 999;
        }
    }
}
