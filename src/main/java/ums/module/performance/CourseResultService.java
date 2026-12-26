package ums.module.performance;

import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.dashboard.DashboardService;
import ums.master.Rank;
import ums.master.RankRepository;
import ums.module.task.TaskPerformanceService;
import ums.notification.NotificationService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.module.performance.CourseResult.Result;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Course results of JCOs, NCOs, Snks and NCs. The Trg Clk (role TRG_CLK) enters and deletes them; SuperAdmin and Admin
 * can too. Each result's
 * rating point (CourseResult.Result.points) counts in the member's overall rating and the performance report together
 * with the task ratings (TaskPerformanceService). Results with 5 points (1st, 2nd, 3rd, A) are the dashboard's unit
 * performers, seen by everyone; each member sees their own results on their profile.
 */
@Service
public class CourseResultService {

    /** The role that enters course results. */
    public static final String TRG_CLK_ROLE = "TRG_CLK";
    /** Results shown as unit performers on the dashboard. */
    public static final Set<Result> TOP_RESULTS = EnumSet.of(Result.FIRST, Result.SECOND, Result.THIRD, Result.A);

    @Autowired
    private CourseResultRepository repository;
    @Autowired
    private AuthUserRepository users;
    @Autowired
    private RankRepository ranks;
    @Autowired
    private DashboardService dashboardService;
    @Autowired
    private NotificationService notificationService;

    /** Roles that enter course results: the Trg Clk, and SuperAdmin / Admin (who have every permission). */
    private static final Set<String> ENTRY_ROLES = Set.of(TRG_CLK_ROLE, "SUPERADMIN", "ADMIN");

    /** True when the signed-in user can enter course results (also used by the dashboard template, @courseResultService). */
    @Transactional(readOnly = true)
    public boolean canCurrentUserEnter() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        AuthUser u = users.findByUsername(auth.getName());
        return u != null && u.getAuthRoles() != null && u.getAuthRoles().stream()
                .anyMatch(r -> r.getAuthority() != null && ENTRY_ROLES.contains(r.getAuthority().toUpperCase(Locale.ROOT)));
    }

    @Transactional(readOnly = true)
    public List<CourseResult> recent() {
        return repository.findTop300ByOrderByCompletedOnDescIdDesc();
    }

    @Transactional(readOnly = true)
    public List<CourseResult> forUser(Long userId) {
        return repository.findByUserIdOrderByCompletedOnDescIdDesc(userId);
    }

    /** Dashboard: the latest results with 5 points (1st, 2nd, 3rd, A). */
    @Transactional(readOnly = true)
    public List<CourseResult> unitPerformers(int n) {
        return repository.findTop20ByResultInOrderByCompletedOnDescIdDesc(TOP_RESULTS).stream().limit(n).toList();
    }

    /** The Trg Clk adds a result for a JCO / NCO / Snk / NC; the member is told. Returns an error or null. */
    @Transactional
    public String add(Long enteredBy, String username, String courseName, String institution, LocalDate completedOn,
                      Result result, String remark) {
        String course = clean(courseName), inst = clean(institution), rem = clean(remark);
        if (username == null || username.isBlank()) return "Choose the member.";
        if (course == null) return "Write the course name.";
        if (course.length() > 150) return "The course name can be at most 150 characters.";
        if (inst != null && inst.length() > 150) return "The institution can be at most 150 characters.";
        if (rem != null && rem.length() > 300) return "The remark can be at most 300 characters.";
        if (completedOn == null) return "Give the date the course ended.";
        if (completedOn.isAfter(LocalDate.now())) return "The course date cannot be in the future.";
        if (result == null) return "Choose the result.";
        AuthUser member = users.findByUsername(username.trim());
        if (member == null) return "No user with username \"" + username.trim() + "\".";
        Rank rank = member.getRankId() == null ? null : ranks.findById(member.getRankId()).orElse(null);
        if (TaskPerformanceService.group(rank) == null) return "Course results are kept for JCOs, NCOs, Snks and NCs only.";

        CourseResult c = new CourseResult();
        c.setUserId(member.getId());
        c.setMemberName(displayName(member));
        c.setCourseName(course);
        c.setInstitution(inst);
        c.setCompletedOn(completedOn);
        c.setResult(result);
        c.setRemark(rem);
        c.setCreatedBy(enteredBy);
        c.setCreatedAt(LocalDateTime.now());
        repository.save(c);
        notificationService.notifyUser(member.getId(), "Course result added",
                course + " · " + result.getLabel(), "/profile/account/" + member.getId());
        return null;
    }

    /** Each listed member's present rank and report group ({rank, group}) by user id: the course list's filters. */
    @Transactional(readOnly = true)
    public Map<Long, String[]> memberRanks(List<CourseResult> list) {
        Map<Long, String[]> out = new HashMap<>();
        Set<Long> ids = new HashSet<>();
        for (CourseResult c : list) ids.add(c.getUserId());
        for (AuthUser u : users.findAllById(ids)) {
            Rank rank = u.getRankId() == null ? null : ranks.findById(u.getRankId()).orElse(null);
            TaskPerformanceService.Group g = TaskPerformanceService.group(rank);
            String label = dashboardService.rankLabel(u.getRankId());
            out.put(u.getId(), new String[]{label == null ? "" : label, g == null ? "" : g.getLabel()});
        }
        return out;
    }

    /** The Trg Clk deletes a wrong entry. */
    @Transactional
    public String delete(Long id) {
        if (!repository.existsById(id)) return "Result not found.";
        repository.deleteById(id);
        return null;
    }

    private String displayName(AuthUser user) {
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = user.getFullName() == null ? user.getUsername() : user.getFullName();
        return (rank == null ? name : rank + " " + name) + " (" + user.getUsername() + ")";
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? null : t;
    }
}
