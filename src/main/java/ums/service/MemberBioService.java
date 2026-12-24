package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.MemberBio;
import ums.model.MemberInfo;
import ums.model.Rank;
import ums.model.auth.AuthUser;
import ums.repo.MemberBioRepository;
import ums.repo.MemberInfoRepository;
import ums.repo.RankRepository;
import ums.repo.auth.AuthUserRepository;
import ums.service.auth.UserAuthorizationService;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A member's biodata for Manpower State (name link): unit details (MemberInfo) and the personal record from the master
 * sheet (MemberBio), with age and service length worked out from the dates. Personal data, so only the member, the
 * officer level, SuperAdmin / Admin / Adjt and those who may edit Manpower open it.
 */
@Service
public class MemberBioService {

    /** One biodata page. Dates are formatted "05 Dec 1990"; ages and lengths "38 yrs 11 months"; null = not in the sheet. */
    public record Bio(Long userId, String name, String armyNo, String rank, String coy, String trade, String skill,
                      boolean hasPhoto, MemberBio sheet, String birthDate, String age, String enrolmentDate,
                      String serviceLength, String unitJoinDate, String unitService) {
        public boolean isCatC() { return sheet != null && sheet.getCatC() != null; }
        public boolean isPunished() { return sheet != null && Boolean.TRUE.equals(sheet.getPunishment()); }
    }

    private static final List<DateTimeFormatter> DATES = List.of(
            DateTimeFormatter.ofPattern("M/d/uuuu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("M/d/uu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("d-MMM-uuuu", Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT));
    private static final DateTimeFormatter SHOW = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    @Autowired
    private AuthUserRepository users;
    @Autowired
    private RankRepository ranks;
    @Autowired
    private MemberInfoRepository infos;
    @Autowired
    private MemberBioRepository bios;
    @Autowired
    private ManpowerService manpower;
    @Autowired
    private UnitTaskService tasks;
    @Autowired
    private UserAuthorizationService authz;

    /** Whether the signed-in user may open biodata of other members. */
    public boolean canCurrentUserViewAll() {
        return manpower.canCurrentUserManage() || tasks.isCurrentUserOfficerLevel() || authz.isAccess("manpower", "EDIT");
    }

    /** The member's biodata, or empty when unknown or not allowed. */
    @Transactional(readOnly = true)
    public Optional<Bio> bio(Long userId) {
        AuthUser u = users.findById(userId).orElse(null);
        if (u == null || u.getRankId() == null) return Optional.empty();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean self = auth != null && auth.getName().equalsIgnoreCase(u.getUsername());
        if (!self && !canCurrentUserViewAll()) return Optional.empty();
        Rank r = ranks.findById(u.getRankId()).orElse(null);
        String rank = r == null ? "" : (r.getShortName() != null && !r.getShortName().isBlank() ? r.getShortName().trim() : r.getEnName());
        MemberInfo mi = infos.findById(userId).orElse(null);
        String coy = mi == null || mi.getCoy() == null ? null
                : ManpowerService.COYS.stream().filter(c -> c[0].equals(mi.getCoy())).map(c -> c[1]).findFirst().orElse(mi.getCoy());
        MemberBio b = bios.findById(userId).orElse(null);
        LocalDate dob = b == null ? null : date(b.getBirthDate());
        LocalDate enrol = b == null ? null : date(b.getEnrolmentDate());
        LocalDate join = b == null ? null : date(b.getUnitJoinDate());
        return Optional.of(new Bio(u.getId(), u.getFullName(), u.getUsername(), rank, coy,
                mi == null ? null : mi.getTrade(), mi == null ? null : mi.getSkill(),
                u.getPhotos() != null && u.getPhotos().startsWith("data:image"), b,
                show(dob, b == null ? null : b.getBirthDate()), since(dob),
                show(enrol, b == null ? null : b.getEnrolmentDate()), since(enrol),
                show(join, b == null ? null : b.getUnitJoinDate()), since(join)));
    }

    private static LocalDate date(String s) {
        if (s == null) return null;
        for (DateTimeFormatter f : DATES) {
            try {
                LocalDate d = LocalDate.parse(s.trim(), f);
                if (d.getYear() < 100) d = d.plusYears(2000);
                return d.isAfter(LocalDate.now()) || d.getYear() < 1940 ? null : d;
            } catch (Exception ignored) {
                // next pattern
            }
        }
        return null;
    }

    private static String show(LocalDate d, String raw) {
        return d != null ? d.format(SHOW) : raw;
    }

    /** "38 yrs 11 months" from the date to today, or null. */
    private static String since(LocalDate d) {
        if (d == null) return null;
        Period p = Period.between(d, LocalDate.now());
        return p.getYears() + (p.getYears() == 1 ? " yr " : " yrs ") + p.getMonths() + (p.getMonths() == 1 ? " month" : " months");
    }
}
