package ums.module.manpower;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.auth.service.UserAuthorizationService;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Which coys the signed-in user may change in Manpower State, Duty Allotment, Parade State and IPFT / RET.
 * <ul>
 *   <li>Manpower, Duty Allotment, Parade State: whoever has the menu's EDIT access changes every coy (SuperAdmin, Admin,
 *       Adjt, BSM), except a CSM, who changes only their own coy. In Manpower a CSM has only VIEW access and changes the
 *       coy / trade / skill of their own coy's members; the master sheet stays with EDIT.</li>
 *   <li>IPFT / RET: SuperAdmin, Admin, Trg Clk and BSM change every coy; a CSM and an Admin NCO only their own coy.</li>
 * </ul>
 * The coy of an appointment account (CSM, Admin NCO) is its member_info.coy, set on the user form. Without a coy such an
 * account changes nothing. Everyone else only views.
 */
@Service
public class CoyAccess {

    public static final String CSM = "CSM";
    public static final String ADMIN_NCO = "ADMIN_NCO";
    /** Roles that need a coy (CSM, Admin NCO). */
    public static final Set<String> COY_ROLES = Set.of(CSM, ADMIN_NCO);
    private static final Set<String> TEST_ALL_ROLES = Set.of("SUPERADMIN", "ADMIN", "TRG_CLK", "BSM");

    /** What a user may change: every coy, one coy, or nothing. */
    public record Scope(boolean all, String coy) {
        public static final Scope NONE = new Scope(false, null);
        public static final Scope ALL = new Scope(true, null);

        /** Whether the user may change anything at all. */
        public boolean any() { return all || coy != null; }

        /** Whether the user may change the given coy (a ManpowerService.COYS key). */
        public boolean allows(String memberCoy) { return all || (coy != null && coy.equals(memberCoy)); }

        /** The coy's label for messages, e.g. "OP Coy". */
        public String label() {
            if (all) return "all coys";
            return coy == null ? "no coy" : ManpowerService.COYS.stream().filter(c -> c[0].equals(coy)).map(c -> c[1])
                    .findFirst().orElse(coy);
        }
    }

    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserRepository users;
    @Autowired
    private MemberInfoRepository infos;

    public Scope manpower() {
        Scope s = byMenu("manpower");
        if (s.any()) return s;
        return roles().contains(CSM) && authz.isAccess("manpower", "VIEW") ? own() : Scope.NONE;
    }

    public Scope dutyAllot() { return byMenu("duty-allot"); }

    public Scope paradeState() { return byMenu("parade-state"); }

    /** IPFT / RET results. */
    public Scope tests() {
        Set<String> roles = roles();
        if (roles.stream().anyMatch(TEST_ALL_ROLES::contains)) return Scope.ALL;
        if (roles.stream().anyMatch(COY_ROLES::contains)) return own();
        return Scope.NONE;
    }

    /** EDIT on the menu gives every coy, but a CSM gets only their coy. */
    private Scope byMenu(String menu) {
        if (!authz.isAccess(menu, "EDIT")) return Scope.NONE;
        Set<String> roles = roles();
        if (roles.contains(CSM) && !roles.contains("SUPERADMIN") && !roles.contains("ADMIN")) return own();
        return Scope.ALL;
    }

    private Scope own() {
        String coy = currentCoy();
        return coy == null ? Scope.NONE : new Scope(false, coy);
    }

    /** The coy of the signed-in account (member_info.coy), or null. */
    @Transactional(readOnly = true)
    public String currentCoy() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return null;
        AuthUser u = users.findByUsername(auth.getName());
        if (u == null) return null;
        return coyOf(u.getId());
    }

    /** An account's coy key, or null when not set or not one of the coys. */
    @Transactional(readOnly = true)
    public String coyOf(Long userId) {
        if (userId == null) return null;
        String coy = infos.findById(userId).map(MemberInfo::getCoy).orElse(null);
        return coy != null && ManpowerService.COYS.stream().anyMatch(c -> c[0].equals(coy)) ? coy : null;
    }

    /** Sets the coy of an appointment account (a blank or unknown coy clears it). */
    @Transactional
    public void setCoy(Long userId, String coy) {
        String given = coy == null ? null : coy.trim().toUpperCase(Locale.ROOT);
        String c = given != null && ManpowerService.COYS.stream().anyMatch(x -> x[0].equals(given)) ? given : null;
        MemberInfo mi = infos.findById(userId).orElse(null);
        if (mi == null) {
            if (c == null) return;
            mi = new MemberInfo();
            mi.setUserId(userId);
        }
        mi.setCoy(c);
        mi.setUpdatedAt(LocalDateTime.now());
        infos.save(mi);
    }

    private static Set<String> roles() {
        Set<String> out = new HashSet<>();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return out;
        for (GrantedAuthority a : auth.getAuthorities()) {
            String name = a.getAuthority();
            out.add(name.startsWith("ROLE_") ? name.substring(5) : name);
        }
        return out;
    }
}
