package ums.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ums.model.MemberInfo;
import ums.model.Rank;
import ums.model.auth.AuthUser;
import ums.repo.MemberInfoRepository;
import ums.repo.RankRepository;
import ums.repo.auth.AuthUserRepository;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Keeps the members in step with the unit's master Google Sheet (the "JCO, ORS INFORMATION" tab): for each row the
 * member's coy, trade, rank and name are set from the sheet. A member is found by army no (the username); a row with
 * no army no is matched by rank and name. A new army no gets a member account that cannot log in (random password, no
 * role) until an admin gives it a password. Members missing from the sheet are only reported, never disabled, since
 * the sheet need not list every coy. The sheet must be shared as "anyone with the link can view".
 */
@Service
public class MasterSheetSyncService {

    private static final Logger LOG = LoggerFactory.getLogger(MasterSheetSyncService.class);
    /** Below this many rows the download is taken as broken and nothing is changed. */
    private static final int MIN_ROWS = 5;

    /** Sheet rank word -> words of the rank's English name. */
    private static final Map<String, String> RANK_ALIASES = Map.ofEntries(
            Map.entry("SWO", "senior warrant officer"), Map.entry("SRWO", "senior warrant officer"),
            Map.entry("MWO", "master warrant officer"), Map.entry("WO", "warrant officer"),
            Map.entry("SGT", "sergeant"), Map.entry("CPL", "corporal"), Map.entry("LCPL", "lance corporal"),
            Map.entry("SNK", "sainik"));

    /** Sheet coy word -> ManpowerService.COYS key. */
    private static final Map<String, String> COY_ALIASES = Map.ofEntries(
            Map.entry("BHQ", "BHQ"), Map.entry("HQ", "HQ"), Map.entry("HQCOY", "HQ"),
            Map.entry("OP", "OP"), Map.entry("OPCOY", "OP"), Map.entry("RDO", "RDO"), Map.entry("RADIO", "RDO"),
            Map.entry("RADIOCOY", "RDO"), Map.entry("RDOCOY", "RDO"), Map.entry("EME", "EME"));

    @Value("${ums.master-sheet.enabled:false}")
    private boolean enabled;
    @Value("${ums.master-sheet.id:}")
    private String sheetId;
    @Value("${ums.master-sheet.tab:JCO, ORS INFORMATION}")
    private String tab;

    @Autowired
    private AuthUserRepository users;
    @Autowired
    private RankRepository ranks;
    @Autowired
    private MemberInfoRepository infos;
    @Autowired
    private PlatformTransactionManager txManager;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL).build();

    /** What the last sync did, for the Manpower State page. */
    public record Result(LocalDateTime at, boolean ok, String message, int rows, int updated, int added,
                         List<String> skipped, List<String> notInSheet) { }

    private volatile Result last;

    public Result last() { return last; }

    public boolean isEnabled() { return enabled && !sheetId.isBlank(); }

    /** Downloads the sheet and applies it. Never throws; the outcome is kept in last(). */
    public synchronized Result sync() {
        Result r;
        if (!isEnabled()) {
            r = new Result(LocalDateTime.now(), false, "The master sheet sync is turned off (ums.master-sheet).", 0, 0, 0, List.of(), List.of());
        } else {
            try {
                List<List<String>> table = parseCsv(download());
                r = new TransactionTemplate(txManager).execute(tx -> apply(table));
            } catch (Exception ex) {
                LOG.warn("Master sheet sync failed: {}", ex.getMessage(), ex);
                r = new Result(LocalDateTime.now(), false, "Sync failed: " + ex.getMessage(), 0, 0, 0, List.of(), List.of());
            }
        }
        if (!r.ok()) LOG.warn("Master sheet: {}", r.message());
        last = r;
        return r;
    }

    private String download() throws IOException, InterruptedException {
        String url = "https://docs.google.com/spreadsheets/d/" + URLEncoder.encode(sheetId.trim(), StandardCharsets.UTF_8)
                + "/gviz/tq?tqx=out:csv&sheet=" + URLEncoder.encode(tab, StandardCharsets.UTF_8).replace("+", "%20");
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).GET().build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() != 200) throw new IOException("the sheet answered HTTP " + res.statusCode() + " (is it shared as \"anyone with the link\"?)");
        String body = res.body();
        if (body.startsWith("<")) throw new IOException("the sheet sent a web page, not data (is it shared as \"anyone with the link\"?)");
        return body;
    }

    /** Runs in one transaction (sync), so a failure part-way changes nothing. */
    private Result apply(List<List<String>> table) {
        if (table.isEmpty()) throw new IllegalStateException("the sheet is empty");
        List<String> head = table.get(0);
        int cArmy = column(head, "ARMY NO"), cCoy = column(head, "COY"), cRank = column(head, "RANK"), cName = column(head, "NAME");
        int cTrade = column(head, "TRADE");
        if (cTrade < 0 && cRank >= 0) cTrade = cRank + 1; // the trade column follows RANK (its heading reads "OP")
        if (cArmy < 0 || cRank < 0 || cName < 0) throw new IllegalStateException("the sheet has no ARMY NO, RANK or NAME column");
        List<List<String>> rows = table.subList(1, table.size()).stream()
                .filter(r -> !cell(r, cName).isEmpty()).toList();
        if (rows.size() < MIN_ROWS) throw new IllegalStateException("only " + rows.size() + " rows came from the sheet; nothing was changed");

        List<Rank> rankList = ranks.findAll();
        Map<Long, MemberInfo> info = new HashMap<>();
        infos.findAll().forEach(i -> info.put(i.getUserId(), i));
        List<AuthUser> enabledUsers = users.findByEnabledTrue();

        int updated = 0, added = 0;
        List<String> skipped = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        Set<String> sheetCoys = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();

        for (List<String> row : rows) {
            String army = cell(row, cArmy).replaceAll("\\s", "");
            String rankWord = cell(row, cRank);
            String name = cell(row, cName).replaceAll("\\s+", " ");
            String coy = COY_ALIASES.get(key(cell(row, cCoy)));
            String trade = cTrade < 0 ? "" : cell(row, cTrade).toUpperCase(Locale.ROOT);
            if (trade.length() > 30) trade = trade.substring(0, 30);
            if (name.length() > 64) name = name.substring(0, 64);
            Rank rank = findRank(rankList, rankWord);
            String who = (rankWord + " " + name + (army.isEmpty() ? "" : " (" + army + ")")).trim();
            if (coy != null) sheetCoys.add(coy);

            AuthUser u;
            if (!army.isEmpty()) {
                if (army.length() > 30) { skipped.add(who + ": army no too long"); continue; }
                u = users.findByUsername(army);
                if (u == null) {
                    u = newMember(army, name, rank);
                    added++;
                } else if (setUser(u, name, rank)) {
                    updated++;
                }
            } else {
                // no army no (often JCOs): the one active member of that rank with that name
                Long rankId = rank == null ? null : rank.getId();
                String n = key(name);
                List<AuthUser> hits = enabledUsers.stream()
                        .filter(x -> Objects.equals(x.getRankId(), rankId) && key(x.getFullName()).equals(n)).toList();
                if (hits.size() != 1) {
                    skipped.add(who + ": no army no" + (hits.isEmpty() ? " and no member with that rank and name" : " and more than one match"));
                    continue;
                }
                u = hits.get(0);
            }
            if (rank == null && !rankWord.isEmpty()) skipped.add(who + ": rank \"" + rankWord + "\" not known, rank left as it was");
            seen.add(u.getId());

            MemberInfo mi = info.get(u.getId());
            String newCoy = coy != null ? coy : (mi == null ? null : mi.getCoy());
            String newTrade = trade.isEmpty() ? null : trade;
            if (mi == null || !Objects.equals(mi.getCoy(), newCoy) || !Objects.equals(mi.getTrade(), newTrade)) {
                if (mi == null) { mi = new MemberInfo(); mi.setUserId(u.getId()); }
                mi.setCoy(newCoy);
                mi.setTrade(newTrade);
                mi.setUpdatedAt(now);
                infos.save(mi);
                info.put(u.getId(), mi);
                updated++;
            }
        }

        // active members of the coys the sheet lists, who are not in it
        Map<Long, Rank> rankById = new HashMap<>();
        rankList.forEach(r -> rankById.put(r.getId(), r));
        List<String> notInSheet = new ArrayList<>();
        for (AuthUser u : enabledUsers) {
            if (seen.contains(u.getId())) continue;
            Rank r = u.getRankId() == null ? null : rankById.get(u.getRankId());
            if (r == null) continue;
            var cat = UnitTaskService.category(r);
            if (cat != ums.model.UnitTask.Category.JCO && cat != ums.model.UnitTask.Category.OR) continue; // the tab holds JCOs and ORs
            MemberInfo mi = info.get(u.getId());
            if (mi == null || mi.getCoy() == null || !sheetCoys.contains(mi.getCoy())) continue;
            notInSheet.add((r.getShortName() == null ? r.getEnName() : r.getShortName()) + " " + u.getFullName() + " (" + u.getUsername() + ")");
        }

        String msg = "Synced " + rows.size() + " rows: " + added + " new, " + updated + " changes.";
        LOG.info("Master sheet: {} {} rows not applied in full, {} members of these coys not in the sheet.", msg, skipped.size(), notInSheet.size());
        skipped.forEach(x -> LOG.info("Master sheet row: {}", x));
        return new Result(now, true, msg, rows.size(), updated, added, skipped, notInSheet);
    }

    /** Sets name and rank from the sheet; true if anything changed. */
    private boolean setUser(AuthUser u, String name, Rank rank) {
        boolean changed = false;
        if (!name.isEmpty() && !name.equals(u.getFullName())) { u.setFullName(name); changed = true; }
        if (rank != null && !rank.getId().equals(u.getRankId())) { u.setRankId(rank.getId()); changed = true; }
        if (changed) users.save(u);
        return changed;
    }

    /** A member account for a new army no: in the lists, but no one can log in with it until a password is set. */
    private AuthUser newMember(String army, String name, Rank rank) {
        AuthUser u = new AuthUser();
        u.setUsername(army);
        u.setFullName(name.isEmpty() ? army : name);
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        u.setPassword(new BCryptPasswordEncoder().encode(HexFormat.of().formatHex(secret)));
        u.setGender("MALE");
        u.setEnabled(true);
        u.setRankId(rank == null ? null : rank.getId());
        u.setCreatedBy(1L);
        u.setCreatedDate(new Timestamp(System.currentTimeMillis()));
        u.setOwnOrganizationParentId(0L);
        u.setAuthRoles(new LinkedHashSet<>());
        return users.save(u);
    }

    private static Rank findRank(List<Rank> list, String word) {
        String k = key(word);
        if (k.isEmpty()) return null;
        for (Rank r : list) if (k.equals(key(r.getShortName()))) return r;
        String en = RANK_ALIASES.getOrDefault(k, word.toLowerCase(Locale.ROOT).trim());
        for (Rank r : list) if (r.getEnName() != null && r.getEnName().trim().equalsIgnoreCase(en)) return r;
        return null;
    }

    /** Upper case, letters and digits only: "Op Coy" -> "OPCOY". */
    private static String key(String s) {
        return s == null ? "" : s.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private static int column(List<String> head, String name) {
        String k = key(name);
        for (int i = 0; i < head.size(); i++) if (key(head.get(i)).equals(k)) return i;
        return -1;
    }

    private static String cell(List<String> row, int i) {
        return i < 0 || i >= row.size() || row.get(i) == null ? "" : row.get(i).trim();
    }

    /** RFC 4180 CSV: quoted cells may hold commas, doubled quotes and new lines. */
    static List<List<String>> parseCsv(String text) {
        List<List<String>> out = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') { cell.append('"'); i++; }
                    else quoted = false;
                } else cell.append(c);
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                row.add(cell.toString()); cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                row.add(cell.toString()); cell.setLength(0);
                out.add(row); row = new ArrayList<>();
            } else cell.append(c);
        }
        if (cell.length() > 0 || !row.isEmpty()) { row.add(cell.toString()); out.add(row); }
        return out;
    }
}
