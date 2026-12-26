package ums.module.manpower;

import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.module.performance.MemberApr;
import ums.module.performance.MemberAprRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the unit's master sheet (the clerks' Google Sheet, as CSV) into the app: for each row whose ARMY NO matches a
 * user, the coy (COY), trade (OP), special skill (SPL SKILL) and every "APR (year)" grade. Columns are found by their
 * header, so new APR years and moved columns need no change here. Users are not created or disabled (that is the
 * later sync); a blank cell keeps what the app has.
 * The sheet comes either from the link in UMS_MASTER_SHEET_URL (the sheet must then be readable by link) or from a CSV
 * file downloaded from it and uploaded on the Manpower page.
 */
@Service
public class MasterSheetService {

    /** What an import did, for the page's message. */
    public record Report(int rows, int matched, int aprs, List<String> notFound, List<String> duplicates) {
        public String getSummary() {
            return rows + " rows read, " + matched + " members updated, " + aprs + " APR grades saved"
                    + (notFound.isEmpty() ? "" : "; no user for " + notFound.size() + ": " + String.join(", ", notFound))
                    + (duplicates.isEmpty() ? "" : "; listed twice: " + String.join(", ", duplicates));
        }
    }

    private static final Pattern APR = Pattern.compile("APR\\s*\\(?\\s*(\\d{4})\\s*\\)?");
    private static final Pattern SHEET_ID = Pattern.compile("/spreadsheets/d/([A-Za-z0-9_-]+)");
    private static final Set<String> EMPTY = Set.of("", "-", "--", "NO", "NIL", "N/A", "NA");

    @Value("${UMS_MASTER_SHEET_URL:}")
    private String sheetUrl;

    @Autowired
    private AuthUserRepository users;
    @Autowired
    private MemberInfoRepository infos;
    @Autowired
    private MemberAprRepository aprs;
    @Autowired
    private ums.module.manpower.MemberBioRepository bios;

    /** True when a sheet link is set (the "Import from master sheet" button). */
    public boolean hasSheetUrl() {
        return sheetUrl != null && !sheetUrl.isBlank();
    }

    /** Downloads the sheet's first tab as CSV from UMS_MASTER_SHEET_URL and imports it. */
    @Transactional
    public Report importFromSheet() throws IOException {
        if (!hasSheetUrl()) throw new IOException("No master sheet link is set (UMS_MASTER_SHEET_URL).");
        Matcher m = SHEET_ID.matcher(sheetUrl);
        String url = m.find() ? "https://docs.google.com/spreadsheets/d/" + m.group(1) + "/export?format=csv" : sheetUrl.trim();
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build();
        HttpResponse<byte[]> res;
        try {
            res = client.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("The download was stopped.");
        }
        String type = res.headers().firstValue("content-type").orElse("");
        if (res.statusCode() != 200 || !type.contains("csv")) {
            throw new IOException("Could not read the master sheet (HTTP " + res.statusCode()
                    + "). It must be shared for reading by link, or upload a CSV instead.");
        }
        return importCsv(new String(res.body(), StandardCharsets.UTF_8));
    }

    /** Imports an uploaded CSV file (File > Download > CSV in Google Sheets). */
    @Transactional
    public Report importCsv(InputStream in) throws IOException {
        return importCsv(new String(in.readAllBytes(), StandardCharsets.UTF_8));
    }

    @Transactional
    public Report importCsv(String csv) throws IOException {
        List<List<String>> rows = parse(csv.startsWith("﻿") ? csv.substring(1) : csv);
        int head = -1;
        for (int i = 0; i < Math.min(rows.size(), 15) && head < 0; i++) {
            if (rows.get(i).stream().anyMatch(c -> norm(c).equals("ARMY NO"))) head = i;
        }
        if (head < 0) throw new IOException("This is not the master sheet: no \"ARMY NO\" column in the first rows.");
        List<String> header = rows.get(head);
        int armyCol = -1, coyCol = -1, tradeCol = -1, skillCol = -1;
        Map<Integer, Integer> aprCols = new LinkedHashMap<>();  // column -> year
        for (int j = 0; j < header.size(); j++) {
            String h = norm(header.get(j));
            if (h.equals("ARMY NO")) armyCol = j;
            else if (h.equals("COY") && coyCol < 0) coyCol = j;
            else if (h.equals("OP") && tradeCol < 0) tradeCol = j;
            else if (h.equals("SPL SKILL")) skillCol = j;
            else {
                Matcher a = APR.matcher(h);
                if (a.matches()) aprCols.put(j, Integer.parseInt(a.group(1)));
            }
        }

        // biodata columns, by header; the family member column has no header: the one holding "FAMILY MEMBER"
        Map<String, Integer> col = new HashMap<>();
        for (int j = 0; j < header.size(); j++) col.putIfAbsent(norm(header.get(j)), j);
        int familyCol = -1;
        for (int i = head + 1; i < rows.size() && familyCol < 0; i++) {
            List<String> r = rows.get(i);
            for (int j = 0; j < r.size(); j++) if (norm(r.get(j)).equals("FAMILY MEMBER")) { familyCol = j; break; }
        }
        Map<Long, ums.module.manpower.MemberBio> bioById = new HashMap<>();
        bios.findAll().forEach(b -> bioById.put(b.getUserId(), b));

        Map<String, AuthUser> byName = new HashMap<>();
        for (AuthUser u : users.findAll()) {
            byName.put(u.getUsername().trim().toUpperCase(Locale.ROOT), u);
            if (u.getBaNo() != null && !u.getBaNo().isBlank()) byName.putIfAbsent(u.getBaNo().trim().toUpperCase(Locale.ROOT), u);
        }
        Map<Long, MemberInfo> info = new HashMap<>();
        infos.findAll().forEach(i -> info.put(i.getUserId(), i));
        Map<String, MemberApr> aprByKey = new HashMap<>();
        aprs.findAll().forEach(a -> aprByKey.put(a.getUserId() + ":" + a.getYear(), a));

        int count = 0, matched = 0, aprCount = 0;
        List<String> notFound = new ArrayList<>(), duplicates = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();
        for (int i = head + 1; i < rows.size(); i++) {
            List<String> r = rows.get(i);
            String army = norm(cell(r, armyCol));
            if (army.isEmpty()) continue;
            count++;
            if (!seen.add(army)) {
                duplicates.add(army);
                continue;
            }
            AuthUser u = byName.get(army);
            if (u == null) {
                notFound.add(army);
                continue;
            }
            matched++;
            MemberInfo mi = info.computeIfAbsent(u.getId(), id -> {
                MemberInfo n = new MemberInfo();
                n.setUserId(id);
                return n;
            });
            String coy = norm(cell(r, coyCol));
            if (ManpowerService.COYS.stream().anyMatch(c -> c[0].equals(coy))) mi.setCoy(coy);
            String trade = ManpowerService.trade(cell(r, tradeCol));
            if (trade != null) mi.setTrade(trade);
            String skill = value(cell(r, skillCol));
            if (skill != null) mi.setSkill(cut(skill, 300));
            mi.setUpdatedAt(now);
            infos.save(mi);
            ums.module.manpower.MemberBio b = bioById.computeIfAbsent(u.getId(), id -> {
                ums.module.manpower.MemberBio n = new ums.module.manpower.MemberBio();
                n.setUserId(id);
                return n;
            });
            b.setFatherName(bio(r, col, "FATHER'S NAME", 100));
            b.setDistrict(bio(r, col, "DIST", 60));
            b.setMobile(mobile(bio(r, col, "MOBILE OF OWN", 30)));
            b.setMobile2(mobile(bio(r, col, "SECOND MOBILE NO", 30)));
            b.setFamilyMember(familyCol >= 0 && norm(cell(r, familyCol)).equals("FAMILY MEMBER"));
            b.setMaritalStatus(bio(r, col, "MARRITAL STATUS", 30));
            b.setNok(bio(r, col, "DETAIL OF NOK", 100));
            b.setChildren(bio(r, col, "CHILDREN", 30));
            b.setBirthDate(bio(r, col, "DT OF BIRTH", 20));
            b.setEnrolmentDate(bio(r, col, "ENROLLMENT DT", 20));
            b.setUnitJoinDate(bio(r, col, "UNIT JOIN DT", 20));
            b.setBloodGroup(bio(r, col, "BLOOD GP", 10));
            b.setCivilEdn(bio(r, col, "CIVIL EDN", 40));
            b.setSplCourse(bio(r, col, "UTILITY/SPL COURSE/CADRE", 300));
            b.setPunishment("YES".equals(norm(cell(r, col.getOrDefault("PUNISHMENT", -1)))));
            String details = cell(r, col.getOrDefault("PUNISHMENT DETAILS", -1));
            b.setPunishmentDetails(details == null || value(details) == null ? null : cut(details.trim(), 4000));
            b.setCatC(bio(r, col, "CAT-C/ PBLM", 300));
            b.setUpdatedAt(now);
            bios.save(b);
            for (Map.Entry<Integer, Integer> e : aprCols.entrySet()) {
                String grade = norm(cell(r, e.getKey()));
                if (grade.isEmpty()) continue;
                MemberApr a = aprByKey.computeIfAbsent(u.getId() + ":" + e.getValue(), k -> {
                    MemberApr n = new MemberApr();
                    n.setUserId(u.getId());
                    n.setYear(e.getValue());
                    return n;
                });
                a.setGrade(cut(grade, 40));
                a.setUpdatedAt(now);
                aprs.save(a);
                aprCount++;
            }
        }
        return new Report(count, matched, aprCount, notFound, duplicates);
    }

    /** CSV (RFC 4180): commas, "quoted" cells with commas, quotes ("") and line breaks. */
    static List<List<String>> parse(String s) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < s.length() && s.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < s.length() && s.charAt(i + 1) == '\n') i++;
                row.add(cell.toString());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !row.isEmpty()) {
            row.add(cell.toString());
            rows.add(row);
        }
        return rows;
    }

    private static String cell(List<String> row, int col) {
        return col < 0 || col >= row.size() ? "" : row.get(col);
    }

    /** Upper case, one space between words. */
    private static String norm(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim().toUpperCase(Locale.ROOT);
    }

    /** A cell as a value, or null for blank / "-" / "NO" / "N/A". */
    private static String value(String s) {
        String v = norm(s);
        return EMPTY.contains(v) ? null : v;
    }

    /** A biodata cell by its header, or null when the column is missing or the cell is blank / "-" / "NO" / "N/A". */
    private static String bio(List<String> r, Map<String, Integer> col, String header, int max) {
        Integer j = col.get(header);
        if (j == null) return null;
        String v = value(cell(r, j));
        return v == null || v.startsWith("#") ? null : cut(v, max);
    }

    /** A mobile no as dialled: the sheet drops the leading 0 ("1715658160" -> "01715658160"). */
    private static String mobile(String v) {
        if (v == null) return null;
        String d = v.replaceAll("[^0-9]", "");
        if (d.length() == 10 && d.startsWith("1")) return "0" + d;
        return d.isEmpty() ? null : d;
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
