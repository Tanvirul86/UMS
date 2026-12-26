package ums.module.manpower;

import ums.auth.model.AuthUser;
import ums.auth.repo.AuthRoleRepository;
import ums.auth.repo.AuthUserRepository;
import ums.master.Rank;
import ums.master.RankRepository;
import ums.module.task.UnitTaskService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.task.UnitTask.Category;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Manpower State: every active member with a rank, coy-wise (officers too, in their coy), with the counts per coy and
 * rank; an officer with any other coy text is listed under "Other". Coy, trade and special skill are kept in MemberInfo (from the master sheet,
 * MasterSheetService); an officer's coy can also be any other text (e.g. ATT). System and appointment accounts (no
 * rank) are left out. SuperAdmin, Admin and Adjt add members (a login with the army no as user name) and remove them
 * (the login is disabled, so it can be restored with its history).
 */
@Service
public class ManpowerService {

    /**
     * Member list order: officers first, all of them by BA no (lower number first) whatever their rank; then everyone
     * else by rank (senior first) and name.
     */
    private static final Comparator<Member> LIST_ORDER = Comparator
            .comparingInt((Member m) -> m.category() == Category.OFFICER ? Integer.MIN_VALUE : m.rankOrder())
            .thenComparingLong(m -> m.category() == Category.OFFICER ? baNumber(m.armyNo()) : 0L)
            .thenComparing(Member::name, String.CASE_INSENSITIVE_ORDER);

    /** The number in a BA no ("BA-10798" gives 10798), or Long.MAX_VALUE when there is none. */
    static long baNumber(String armyNo) {
        if (armyNo == null) return Long.MAX_VALUE;
        String digits = armyNo.replaceAll("\\D", "");
        if (digits.isEmpty() || digits.length() > 18) return Long.MAX_VALUE;
        return Long.parseLong(digits);
    }

    /** Coy key and label, in page order. */
    public static final List<String[]> COYS = List.of(
            new String[]{"BHQ", "BHQ"}, new String[]{"HQ", "HQ Coy"}, new String[]{"OP", "OP Coy"}, new String[]{"RDO", "Radio Coy"},
            new String[]{"EME", "EME"});
    public static final String NO_COY = "NONE";
    /** Coy filter key for any coy that is not one of COYS (an officer's own text). */
    public static final String OTHER_COY = "OTHER";
    /** Roles that may add and remove members. */
    public static final Set<String> MANAGER_ROLES = Set.of("SUPERADMIN", "ADMIN", "ADJT");
    /** First password of a member added here; they change it on their profile. */
    public static final String FIRST_PASSWORD = "123456";

    /** The unit's trades, in filter order; a trade not in this list (a stray name or "-" from the sheet) is not kept. */
    public static final List<String> TRADES = List.of(
            "OP", "D/S", "CRYPTO", "TECH", "CLK", "SMT CLK", "W/S", "COOK", "YOFS", "FOFS", "C&J", "DTMN", "E&BR", "AEC", "EME");

    /** The trade in upper case when it is one of TRADES, else null. */
    public static String trade(String value) {
        if (value == null) return null;
        String t = value.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        return TRADES.contains(t) ? t : null;
    }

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
    @Autowired
    private AuthRoleRepository roles;

    public record Member(Long userId, String armyNo, String rank, int rankOrder, Category category, String column,
                         String trade, String name, String coy, String skill) {
        /** Words to search in (army no, rank, trade, skill, name, coy), lower case. */
        public String getSearch() {
            return (armyNo + " " + rank + " " + (trade == null ? "" : trade) + " " + (skill == null ? "" : skill) + " " + name
                    + " " + (coy == null ? "" : coy)).toLowerCase(Locale.ROOT);
        }
        /** The coy filter key: BHQ / HQ / OP / RDO, OTHER for any other text, "" when not set. */
        public String getCoyKey() {
            if (coy == null || NO_COY.equals(coy)) return "";
            return COYS.stream().anyMatch(c -> c[0].equals(coy)) ? coy : OTHER_COY;
        }
        /** The coy as shown: "OP Coy", the officer's own text, or "". */
        public String getCoyLabel() {
            if (coy == null || NO_COY.equals(coy)) return "";
            return COYS.stream().filter(c -> c[0].equals(coy)).map(c -> c[1]).findFirst().orElse(coy);
        }
        public boolean isOfficer() { return category == Category.OFFICER; }
        /** The skill's parts, "|" around each, lower case: the skill filter matches a whole part. */
        public String getSkillKeys() {
            StringBuilder b = new StringBuilder("|");
            for (String k : skillParts(skill)) b.append(k.toLowerCase(Locale.ROOT)).append('|');
            return b.toString();
        }
    }

    /** The skill filter's choices, in page order; any other skill counts as OTHER_SKILL. */
    public static final List<String> SKILLS = List.of(
            "GOOD OPERATOR", "RADIO OPERATOR", "EXCHANGE OPERATOR", "CRYPTO", "IT", "TECHNICIAN", "LINEMAN", "DTMN",
            "E&BR", "W/S", "CLERK", "COOK", "DRIVER", "FOOTBALL", "HOCKEY", "BASKETBALL", "VOLLEYBALL", "CRICKET",
            "KABADDI", "RUGBY", "FENCING", "WUSHU", "DRILL", "ASSAULT COURSE", "BAYONET FIGHTING", "FIRING", "CULTURAL",
            "AZAN / QIRAT", "BUGLER", "ENGLISH", "KOTE NCO", "STORE NCO", "MESS", "MEDICAL ASSISTANT");
    public static final String OTHER_SKILL = "OTHER";

    /** Spellings in the master sheet and the skill they mean (each skill also matches itself). */
    private static final Map<String, String> SKILL_ALIASES = new HashMap<>();
    /** Pieces that are no skill (left over from the sheet), dropped. */
    private static final Set<String> NOT_SKILLS = Set.of("E", "S", "BR", "W", "D", "C", "J", "FRESH NCO", "NEW CLK",
            "GOOD NCO", "CAT C", "MESS C");

    static {
        for (String k : SKILLS) SKILL_ALIASES.put(k, k);
        alias("GOOD OPERATOR", "OPERATOR", "GOOD OP");
        alias("RADIO OPERATOR", "GOOD RADIO OPERATOR", "GOOD OPERATOR RADIO", "GOOD RADIO", "GOOD OP RADIO", "GOOD RADIO OP",
                "RDO OPERATOR");
        alias("EXCHANGE OPERATOR", "EXCHANGE", "GOOD EXCHANGE OPERATOR", "EXCHENGE OPERATOR");
        alias("CRYPTO", "GOOD CRYPTOGRAPHER", "CRYPTOGRAPHER");
        alias("IT", "IT EXPERT", "ICT", "ICT EXPART", "IT NCO", "COMPUTER HARDWARE", "CCTV", "COMPUTER");
        alias("TECHNICIAN", "GOOD TECH", "GOOD TECHENICIAN", "TECH");
        alias("LINEMAN", "GOOD LINEMAN");
        alias("DTMN", "GOOD DTMN");
        alias("E&BR", "GOOD E&BR");
        alias("W/S", "GOOD W/S");
        alias("CLERK", "CLK", "COY CLK", "GOOD CLK", "GOOG CLK", "SMT CLK", "GOOD SMT CLK");
        alias("COOK", "GOOD COOK", "GOOD SNK MESS COOK", "GOOD FILD MESS COOK", "CANTEEN COOK", "VIP COOK");
        alias("DRIVER", "GOOD DRIVER", "GOOD DVR", "DVR", "WECK DRIVER");
        alias("FOOTBALL", "FOOTBALL ARMY TEAM", "NATIONAL FOOTBALL TEAM");
        alias("HOCKEY", "HOCKY");
        alias("VOLLEYBALL", "VOLLYBALL", "VOLLYEBALL");
        alias("CRICKET", "AMRY CRICKET TEEM ATTACH", "ARMY CRICKET TEAM");
        alias("KABADDI", "GOOD KABADI PLAYER", "KABADI");
        alias("RUGBY", "RAGBI");
        alias("FENCING", "FINSING ARMY TEAM", "FINSING");
        alias("DRILL", "DRILL CMPT", "DRIL", "DRIL CMPT", "DRIL COURSE");
        alias("BAYONET FIGHTING", "BAYONET FTG", "BAYONET", "BAYONET FITING", "BAYONET CMPT");
        alias("FIRING", "FIRE", "FIRE CMPT");
        alias("CULTURAL", "ARMY CULTURAL TEEM", "MUSICAL INSTRUMENT");
        alias("AZAN / QIRAT", "AZAN KERAT", "AZAN", "KERAT", "QIRAT");
        alias("BUGLER", "BEUGOLAR");
        alias("KOTE NCO", "KOT NCO");
        alias("STORE NCO", "AMMO NCO", "POL NCO", "TM SHOP NCO", "BK NCO ASSISTANT", "IT STORE MAN", "RDO STOREMAN", "STOREMAN");
        alias("MESS", "JCO MESS");
        alias("MEDICAL ASSISTANT", "MEDICAL ASSISTEN");
    }

    private static void alias(String skill, String... spellings) {
        for (String a : spellings) SKILL_ALIASES.put(a, skill);
    }

    /**
     * A skill cell as filter skills: split on , / & ; AND (keeping D/S, W/S, E&BR, C&J whole), each piece taken to its
     * skill in SKILLS, OTHER_SKILL when it is none of them; stray pieces are dropped.
     * "GOOD DVR, FOOTBALL & HOCKY" -> DRIVER, FOOTBALL, HOCKEY.
     */
    public static List<String> skillParts(String skill) {
        List<String> out = new ArrayList<>();
        if (skill == null) return out;
        String text = skill.toUpperCase(Locale.ROOT).replace("D/S", "D\u0001S").replace("W/S", "W\u0001S")
                .replace("E&BR", "E\u0002BR").replace("C&J", "C\u0002J");
        for (String p : text.split("\\s*(,|/|&|;|\\bAND\\b)\\s*")) {
            String t = p.replace('\u0001', '/').replace('\u0002', '&').replaceAll("\\s+", " ").trim();
            if (t.isEmpty() || NOT_SKILLS.contains(t)) continue;
            String k = SKILL_ALIASES.getOrDefault(t, OTHER_SKILL);
            if (!out.contains(k)) out.add(k);
        }
        return out;
    }

    /** One coy's members (in rank order) and its counts per COLUMNS key. */
    public record CoyGroup(String key, String label, List<Member> members, Map<String, Integer> counts) {
        public int getTotal() { return members.size(); }
    }

    /** trades and skills: the filter choices, most common first. */
    public record State(List<CoyGroup> coys, Map<String, Integer> totals, int total, List<String> ranks,
                        List<String> trades, List<String> skills) { }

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
                    mi == null ? null : mi.getTrade(), u.getFullName() == null ? "" : u.getFullName(), coy,
                    mi == null ? null : mi.getSkill()));
        }
        all.sort(LIST_ORDER);

        List<CoyGroup> groups = new ArrayList<>();
        Map<String, Integer> totals = emptyCounts();
        List<String[]> coys = new ArrayList<>(COYS);
        coys.add(new String[]{OTHER_COY, "Other"});
        coys.add(new String[]{NO_COY, "Coy not set"});
        for (String[] c : coys) {
            List<Member> list = all.stream().filter(m -> groupKey(m).equals(c[0])).toList();
            if (list.isEmpty() && (NO_COY.equals(c[0]) || OTHER_COY.equals(c[0]))) continue;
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
        return new State(groups, totals, all.size(), rankList, TRADES, SKILLS);
    }

    /** The group a member is listed in: their coy, OTHER_COY for an officer's own coy text, NO_COY when not set. */
    private static String groupKey(Member m) {
        String k = m.getCoyKey();
        return k.isEmpty() ? NO_COY : k;
    }

    /** Members removed from the manpower (disabled logins with a rank), for restoring. */
    @Transactional(readOnly = true)
    public List<Member> removed() {
        Map<Long, Rank> rankById = new HashMap<>();
        ranks.findAll().forEach(r -> rankById.put(r.getId(), r));
        List<Member> out = new ArrayList<>();
        for (AuthUser u : users.findAll()) {
            if (Boolean.TRUE.equals(u.getEnabled())) continue;
            Rank r = u.getRankId() == null ? null : rankById.get(u.getRankId());
            if (r == null) continue;
            Category cat = UnitTaskService.category(r);
            String label = r.getShortName() != null && !r.getShortName().isBlank() ? r.getShortName().trim() : r.getEnName();
            out.add(new Member(u.getId(), u.getUsername(), label, order(r), cat, column(cat, label), null,
                    u.getFullName() == null ? "" : u.getFullName(), null, null));
        }
        out.sort(LIST_ORDER);
        return out;
    }

    /** Ranks for the add form, senior first. */
    @Transactional(readOnly = true)
    public List<Rank> rankChoices() {
        List<Rank> list = new ArrayList<>();
        for (Rank r : ranks.findAll()) if (UnitTaskService.category(r) != Category.OTHER) list.add(r);
        list.sort(Comparator.comparingInt(ManpowerService::order));
        return list;
    }

    /** Whether the signed-in user may add and remove members (SuperAdmin, Admin, Adjt). */
    public boolean canCurrentUserManage() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        for (GrantedAuthority a : auth.getAuthorities()) {
            String name = a.getAuthority().startsWith("ROLE_") ? a.getAuthority().substring(5) : a.getAuthority();
            if (MANAGER_ROLES.contains(name)) return true;
        }
        return false;
    }

    /**
     * Adds a member: a login with the army no as user name and FIRST_PASSWORD, role USER, plus coy and trade. An army no
     * that was removed before is restored instead. Returns an error, or null.
     */
    @Transactional
    public String add(Long addedBy, String armyNo, Long rankId, String name, String coy, String trade, String mobile) {
        String no = armyNo == null ? "" : armyNo.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
        String full = name == null ? "" : name.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        if (no.isEmpty()) return "Enter the army / BA no.";
        if (no.length() > 30) return "The army no can be at most 30 characters.";
        if (full.isEmpty()) return "Enter the name.";
        if (full.length() > 64) return "The name can be at most 64 characters.";
        Rank rank = rankId == null ? null : ranks.findById(rankId).orElse(null);
        if (rank == null || UnitTaskService.category(rank) == Category.OTHER) return "Choose the rank.";
        AuthUser old = users.findByUsername(no);
        if (old != null) {
            if (Boolean.TRUE.equals(old.getEnabled())) return no + " is already in the manpower.";
            old.setEnabled(true);
            users.save(old);
            return null;
        }
        String mob = mobile == null || mobile.isBlank() ? "NA-" + no : mobile.trim();
        if (mob.length() > 30) return "The mobile no can be at most 30 characters.";
        if (users.findAll().stream().anyMatch(u -> mob.equals(u.getMobile()))) return "This mobile no is used by another member.";
        AuthUser by = addedBy == null ? null : users.findById(addedBy).orElse(null);
        AuthUser u = new AuthUser();
        u.setUsername(no);
        u.setBaNo(no);
        u.setFullName(full);
        u.setRankId(rank.getId());
        u.setMobile(mob);
        u.setEmail(cutEmail(no.toLowerCase(Locale.ROOT) + "@ums.local"));
        u.setGender("MALE");
        u.setPassword(new BCryptPasswordEncoder().encode(FIRST_PASSWORD));
        u.setOrganizationId(by == null ? null : by.getOrganizationId());
        u.setOwnOrganizationParentId(0L);
        u.setCreatedBy(addedBy == null ? 0L : addedBy);
        u.setCreatedDate(new Timestamp(System.currentTimeMillis()));
        roles.findById(3L).ifPresent(r -> u.setAuthRoles(new LinkedHashSet<>(Set.of(r))));
        users.save(u);
        String error = update(u.getId(), coy, trade);
        return error;
    }

    private static String cutEmail(String email) {
        return email.length() <= 30 ? email : email.substring(email.length() - 30);
    }

    /** Removes a member from the manpower: the login is disabled (kept with its history, can be restored). */
    @Transactional
    public String remove(Long userId, Long byUserId) {
        AuthUser u = users.findById(userId).orElse(null);
        if (u == null || u.getRankId() == null) return "Member not found.";
        if (u.getId().equals(byUserId)) return "You cannot remove yourself.";
        u.setEnabled(false);
        users.save(u);
        return null;
    }

    /** Puts a removed member back. */
    @Transactional
    public String restore(Long userId) {
        AuthUser u = users.findById(userId).orElse(null);
        if (u == null) return "Member not found.";
        u.setEnabled(true);
        users.save(u);
        return null;
    }

    private static List<String> byCount(Map<String, Integer> counts) {
        List<String> out = new ArrayList<>(counts.keySet());
        out.sort(Comparator.comparing((String k) -> -counts.get(k)).thenComparing(Comparator.naturalOrder()));
        return out;
    }

    /** Sets a member's coy and trade. Returns an error or null. */
    @Transactional
    public String update(Long userId, String coy, String trade) {
        return update(userId, coy, trade, null);
    }

    /** Sets a member's coy, trade and (when skill is not null) special skill; "" clears the skill. Returns an error or null. */
    @Transactional
    public String update(Long userId, String coy, String trade, String skill) {
        AuthUser u = users.findById(userId).orElse(null);
        if (u == null) return "Member not found.";
        String c = coy == null || coy.isBlank() ? null : coy.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        boolean officer = u.getRankId() != null && UnitTaskService.category(ranks.findById(u.getRankId()).orElse(null)) == Category.OFFICER;
        if (c != null && COYS.stream().noneMatch(x -> x[0].equals(c))) {
            // an officer's coy can be any short text (e.g. ATT, COURSE); others must be in a coy
            if (!officer) return "Unknown coy.";
            if (c.length() > 30) return "The coy can be at most 30 characters.";
        }
        String t = trade(trade);
        if (t == null && trade != null && !trade.isBlank()) return "Unknown trade.";
        MemberInfo mi = infos.findById(userId).orElseGet(MemberInfo::new);
        mi.setUserId(userId);
        mi.setCoy(c);
        mi.setTrade(t);
        if (skill != null) {
            String k = skill.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
            if (k.length() > 300) return "The special skill can be at most 300 characters.";
            mi.setSkill(k.isEmpty() ? null : k);
        }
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
        String label = coy == null ? "no coy" : COYS.stream().filter(c -> c[0].equals(coy)).map(c -> c[1]).findFirst().orElse(coy);
        return "Saved: " + rank + u.getFullName() + " (" + u.getUsername() + "), " + label + ".";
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
