package ums.module.leave;

import ums.auth.model.AuthUser;
import ums.auth.service.AuthUserService;
import ums.auth.service.UserAuthorizationService;
import ums.dashboard.DashboardService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.module.leave.LeaveEvent.Kind;
import ums.module.leave.LeaveReportService.Report;
import ums.module.leave.LeaveReportService.Row;
import ums.module.leave.LeaveService.Actor;
import ums.module.manpower.ManpowerService.Member;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/**
 * Leave Management. Permissions (Access screen, menu url "leave"):
 * VIEW = open the module and see own leave, ADD = apply, and ask for an extension or cancellation of own approved
 * leave, EDIT = approver (CSM, Coy Comd, Adjt, Admin): pending queue, approve / reject applications and requests,
 * on leave today, all records.
 * Menu url "leave-monitor" VIEW (BSM) = the same lists, the calendar and reports, read only (no approve / reject).
 * Menu url "leave-joining" EDIT (Adjt, Admin) = confirm a member's joining. Menu url "leave-balance" EDIT (Admin) =
 * set the yearly entitlements. SUPERADMIN and ADMIN pass every check (UserAuthorizationService).
 */
@Controller
@RequestMapping("leave")
public class LeaveController {

    /** Sees every member's leave (lists, calendar, reports): approvers, the BSM, the joining clerks. */
    private static final String MONITOR = "@userAuthorizationService.isAccess('leave','EDIT') or "
            + "@userAuthorizationService.isAccess('leave-monitor','VIEW') or @userAuthorizationService.isAccess('leave-joining','EDIT')";

    private static final Set<String> TABS = Set.of("pending", "requests", "today", "upcoming", "joining", "records", "mine");
    private static final List<Integer> UPCOMING_DAYS = List.of(7, 15, 30);

    @Autowired
    private LeaveService leaveService;
    @Autowired
    private LeaveReportService reports;
    @Autowired
    private LeaveBalanceService balanceService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    /** A request with its leave and the member's coy / rank, for the Requests tab. */
    public record RequestRow(LeaveEvent request, Row row) { }

    /** A joining confirmation with its leave, for the joining history. */
    public record JoiningRow(LeaveEvent event, Row row) { }

    // ------------------------------------------------------------------ lists (tabs)

    @PreAuthorize("@userAuthorizationService.isAccess('leave','VIEW')")
    @GetMapping
    public String index(@RequestParam(required = false) String tab,
                        @RequestParam(required = false) LeaveApplication.Status status,
                        @RequestParam(required = false) Integer days, Model model) {
        boolean canMonitor = nav(model);
        if (tab == null || !TABS.contains(tab) || (!canMonitor && !"mine".equals(tab))) {
            tab = canMonitor ? "pending" : "mine";
        }
        int upcomingDays = days != null && UPCOMING_DAYS.contains(days) ? days : 30;
        List<LeaveApplication> list = switch (tab) {
            case "pending" -> leaveService.pending();
            case "today" -> leaveService.onLeave(LocalDate.now());
            case "upcoming" -> leaveService.upcoming(upcomingDays);
            case "records" -> leaveService.records(status);
            case "requests", "joining" -> List.of();
            default -> leaveService.mine(actor().userId());
        };
        List<Row> rows = reports.rows(list);
        if ("requests".equals(tab)) model.addAttribute("requests", requestRows());
        if ("joining".equals(tab)) {
            model.addAttribute("dueToday", reports.rows(leaveService.dueToday()));
            model.addAttribute("overdue", reports.rows(leaveService.overdue()));
            model.addAttribute("joinings", joiningRows());
        }
        if ("mine".equals(tab)) {
            Map<Long, LeaveEvent> open = new HashMap<>();
            for (LeaveApplication l : list) {
                LeaveEvent e = leaveService.openRequest(l.getId());
                if (e != null) open.put(l.getId(), e);
            }
            model.addAttribute("openRequests", open);
        }
        if (canMonitor) model.addAttribute("summary", reports.summary());
        model.addAttribute("tab", tab);
        model.addAttribute("rows", rows);
        model.addAttribute("upcomingDays", upcomingDays);
        model.addAttribute("upcomingChoices", UPCOMING_DAYS);
        model.addAttribute("me", actor().userId());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("filterStatus", status);
        model.addAttribute("statuses", LeaveApplication.Status.values());
        return "leave/index";
    }

    // ------------------------------------------------------------------ one application

    @PreAuthorize("@userAuthorizationService.isAccess('leave','VIEW')")
    @GetMapping("/{id:\\d+}")
    public String detail(@PathVariable Long id, Model model) {
        boolean canMonitor = nav(model);
        LeaveApplication leave = leaveService.find(id);
        if (leave == null) return "redirect:/leave";
        Actor me = actor();
        boolean own = leave.getUserId().equals(me.userId());
        if (!own && !canMonitor) throw new AccessDeniedException("Not your leave");

        LocalDate today = LocalDate.now();
        boolean approved = leave.getStatus() == LeaveApplication.Status.APPROVED;
        LeaveEvent open = leaveService.openRequest(id);
        List<LeaveEvent> history = leaveService.history(id);
        boolean canApply = (boolean) model.getAttribute("canApply");
        boolean canApprove = (boolean) model.getAttribute("canApprove");
        boolean canJoin = (boolean) model.getAttribute("canJoin");

        model.addAttribute("leave", leave);
        model.addAttribute("row", reports.rows(List.of(leave)).get(0));
        model.addAttribute("history", history);
        model.addAttribute("legacy", history.stream().noneMatch(e -> e.getKind() == Kind.APPLIED));
        model.addAttribute("open", open);
        model.addAttribute("own", own);
        model.addAttribute("today", today);
        model.addAttribute("maxDays", LeaveService.MAX_DAYS);
        boolean requestable = own && canApply && approved && !leave.isJoined() && open == null;
        model.addAttribute("canExtend", requestable);
        model.addAttribute("canAskCancel", requestable && leave.getFromDate().isAfter(today));
        model.addAttribute("canWithdraw", own && open != null);
        model.addAttribute("canDecideRequest", canApprove && open != null && !own);
        model.addAttribute("canDecide", canApprove && leave.getStatus() == LeaveApplication.Status.PENDING && !own);
        model.addAttribute("canCancelPending", own && leave.getStatus() == LeaveApplication.Status.PENDING);
        model.addAttribute("canConfirmJoining", canJoin && approved && !leave.isJoined() && !own && today.isAfter(leave.getFromDate()));
        return "leave/detail";
    }

    // ------------------------------------------------------------------ apply (existing)

    @PreAuthorize("@userAuthorizationService.isAccess('leave','ADD')")
    @GetMapping("/apply")
    public String form(Model model) {
        AuthUser user = currentUser();
        model.addAttribute("types", LeaveApplication.Type.values());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("fromDate", LocalDate.now());
        model.addAttribute("leaveAddress", user.getLeaveAddress());
        model.addAttribute("contactNo", user.getMobile() != null && user.getMobile().matches("0\\d{10}") ? user.getMobile() : null);
        model.addAttribute("balances", balancesSet(user.getId()));
        return "leave/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','ADD')")
    @PostMapping("/apply")
    public String apply(@RequestParam(required = false) LeaveApplication.Type leaveType,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
                        @RequestParam(required = false) String reason, @RequestParam(required = false) String leaveAddress,
                        @RequestParam(required = false) String contactNo, Model model, RedirectAttributes redirect) {
        Actor actor = actor();
        String error = leaveService.apply(actor, leaveType, fromDate, toDate, reason, leaveAddress, contactNo);
        if (error == null) {
            redirect.addFlashAttribute("flash", "Leave applied for. It is waiting for approval.");
            redirect.addFlashAttribute("flashOk", true);
            return "redirect:/leave?tab=mine";
        }
        model.addAttribute("types", LeaveApplication.Type.values());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("leaveType", leaveType);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("reason", reason);
        model.addAttribute("leaveAddress", leaveAddress);
        model.addAttribute("contactNo", contactNo);
        model.addAttribute("balances", balancesSet(actor.userId()));
        model.addAttribute("error", error);
        return "leave/form";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','EDIT')")
    @PostMapping("/{id}/approve")
    public String approve(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes redirect) {
        return done(leaveService.approve(id, actor()), "Leave approved.", back, "pending", id, redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','EDIT')")
    @PostMapping("/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String remarks,
                         @RequestParam(required = false) String back, RedirectAttributes redirect) {
        return done(leaveService.reject(id, actor(), remarks), "Leave rejected.", back, "pending", id, redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','VIEW')")
    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes redirect) {
        return done(leaveService.cancel(id, actor()), "Leave application cancelled.", back, "mine", id, redirect);
    }

    // ------------------------------------------------------------------ requests on approved leave

    @PreAuthorize("@userAuthorizationService.isAccess('leave','ADD')")
    @PostMapping("/{id}/extension")
    public String extension(@PathVariable Long id,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate returnDate,
                            @RequestParam(required = false) String reason, RedirectAttributes redirect) {
        return done(leaveService.requestExtension(id, actor(), returnDate, reason),
                "Extension asked for. It is waiting for approval.", "detail", "mine", id, redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','ADD')")
    @PostMapping("/{id}/cancellation")
    public String cancellation(@PathVariable Long id, @RequestParam(required = false) String reason, RedirectAttributes redirect) {
        return done(leaveService.requestCancellation(id, actor(), reason),
                "Cancellation asked for. It is waiting for approval.", "detail", "mine", id, redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','VIEW')")
    @PostMapping("/request/{eventId}/withdraw")
    public String withdraw(@PathVariable Long eventId, @RequestParam(required = false) Long leaveId, RedirectAttributes redirect) {
        return done(leaveService.withdrawRequest(eventId, actor()), "Request withdrawn.", "detail", "mine", leaveId, redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','EDIT')")
    @PostMapping("/request/{eventId}/approve")
    public String approveRequest(@PathVariable Long eventId, @RequestParam(required = false) String remarks,
                                 @RequestParam(required = false) Long leaveId, @RequestParam(required = false) String back,
                                 RedirectAttributes redirect) {
        return done(leaveService.decideRequest(eventId, actor(), true, remarks), "Request approved.", back, "requests", leaveId, redirect);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave','EDIT')")
    @PostMapping("/request/{eventId}/reject")
    public String rejectRequest(@PathVariable Long eventId, @RequestParam(required = false) String remarks,
                                @RequestParam(required = false) Long leaveId, @RequestParam(required = false) String back,
                                RedirectAttributes redirect) {
        return done(leaveService.decideRequest(eventId, actor(), false, remarks), "Request rejected.", back, "requests", leaveId, redirect);
    }

    // ------------------------------------------------------------------ joining

    @PreAuthorize("@userAuthorizationService.isAccess('leave-joining','EDIT')")
    @PostMapping("/{id}/joining")
    public String joining(@PathVariable Long id,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joinedOn,
                          @RequestParam(required = false) String remarks, @RequestParam(required = false) String back,
                          RedirectAttributes redirect) {
        return done(leaveService.confirmJoining(id, actor(), joinedOn, remarks), "Joining confirmed.", back, "joining", id, redirect);
    }

    // ------------------------------------------------------------------ calendar and reports

    @PreAuthorize(MONITOR)
    @GetMapping("/calendar")
    public String calendar(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                           @RequestParam(required = false) String coy, @RequestParam(required = false) String rank,
                           @RequestParam(required = false) LeaveApplication.Type type, @RequestParam(required = false) Integer high,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day, Model model) {
        nav(model);
        YearMonth m = month == null ? YearMonth.now() : month;
        String c = blank(coy), r = blank(rank);
        model.addAttribute("cal", reports.calendar(m, c, r, type, high, day));
        model.addAttribute("coy", c);
        model.addAttribute("rank", r);
        model.addAttribute("type", type);
        model.addAttribute("high", high);
        model.addAttribute("coys", LeaveReportService.coys());
        model.addAttribute("ranks", LeaveReportService.ranks());
        model.addAttribute("types", LeaveApplication.Type.values());
        model.addAttribute("tab", "calendar");
        return "leave/calendar";
    }

    /** The report as an Excel (CSV) download: the same tables as the page. */
    @PreAuthorize(MONITOR)
    @GetMapping(value = "/reports", params = "format=csv")
    public ResponseEntity<String> reportCsv(@RequestParam(required = false) String kind, @RequestParam(required = false) Integer year,
                                            @RequestParam(required = false) Integer month, @RequestParam(required = false) Long member) {
        String k = reportKind(kind);
        Report report = report(k, year, month, member);
        if (report == null) return ResponseEntity.badRequest().body("Choose a member first.");
        String name = "leave-" + k + "-" + report.period().replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-|-$", "") + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(LeaveReportService.csv(report));
    }

    @PreAuthorize(MONITOR)
    @GetMapping("/reports")
    public String reports(@RequestParam(required = false) String kind, @RequestParam(required = false) Integer year,
                          @RequestParam(required = false) Integer month, @RequestParam(required = false) Long member, Model model) {
        String k = reportKind(kind);
        LocalDate today = LocalDate.now();
        int y = reportYear(year);
        Integer mo = month != null && month >= 1 && month <= 12 ? month : null;
        Report report = report(k, year, month, member);
        nav(model);
        model.addAttribute("kind", k);
        model.addAttribute("kinds", LeaveReportService.KINDS);
        model.addAttribute("year", y);
        model.addAttribute("month", "monthly".equals(k) && mo == null ? Integer.valueOf(today.getMonthValue()) : mo);
        model.addAttribute("member", member);
        model.addAttribute("members", reports.members().values().stream()
                .sorted(Comparator.comparing(Member::name, String.CASE_INSENSITIVE_ORDER)).toList());
        model.addAttribute("years", years());
        Map<Integer, String> monthNames = new LinkedHashMap<>();
        for (java.time.Month m : java.time.Month.values()) {
            monthNames.put(m.getValue(), m.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH));
        }
        model.addAttribute("monthNames", monthNames.entrySet());
        model.addAttribute("report", report);
        model.addAttribute("tab", "reports");
        return "leave/reports";
    }

    // ------------------------------------------------------------------ balance

    @PreAuthorize("@userAuthorizationService.isAccess('leave','VIEW')")
    @GetMapping("/balance")
    public String balance(@RequestParam(required = false) Integer year, @RequestParam(required = false) Long member, Model model) {
        boolean canMonitor = nav(model);
        int y = year != null && year >= 2000 && year <= LocalDate.now().getYear() + 1 ? year : LocalDate.now().getYear();
        Long who = canMonitor && member != null ? member : actor().userId();
        model.addAttribute("year", y);
        model.addAttribute("years", years());
        model.addAttribute("member", who);
        model.addAttribute("balances", balanceService.balances(who, y));
        model.addAttribute("rules", balanceService.rules());
        model.addAttribute("types", LeaveApplication.Type.values());
        model.addAttribute("maxPerYear", LeaveBalanceService.MAX_DAYS_PER_YEAR);
        if (canMonitor) {
            model.addAttribute("members", reports.members().values().stream()
                    .sorted(Comparator.comparing(Member::name, String.CASE_INSENSITIVE_ORDER)).toList());
        }
        model.addAttribute("tab", "balance");
        return "leave/balance";
    }

    @PreAuthorize("@userAuthorizationService.isAccess('leave-balance','EDIT')")
    @PostMapping("/balance")
    public String saveBalance(@RequestParam Map<String, String> form, RedirectAttributes redirect) {
        Map<LeaveApplication.Type, String> days = new EnumMap<>(LeaveApplication.Type.class);
        Set<LeaveApplication.Type> enforce = EnumSet.noneOf(LeaveApplication.Type.class);
        for (LeaveApplication.Type t : LeaveApplication.Type.values()) {
            days.put(t, form.get("days." + t.name()));
            if ("on".equals(form.get("enforce." + t.name())) || "true".equals(form.get("enforce." + t.name()))) enforce.add(t);
        }
        String error = balanceService.save(days, enforce, actor().display());
        redirect.addFlashAttribute("flash", error == null ? "Leave entitlements saved." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/leave/balance";
    }

    // ------------------------------------------------------------------ helpers

    private static String reportKind(String kind) {
        return LeaveReportService.KINDS.stream().map(x -> x[0]).filter(x -> x.equals(kind)).findFirst().orElse("monthly");
    }

    private static int reportYear(Integer year) {
        int now = LocalDate.now().getYear();
        return year != null && year >= 2000 && year <= now + 1 ? year : now;
    }

    /** The report asked for; null for the member history before a member is chosen. */
    private Report report(String kind, Integer year, Integer month, Long member) {
        int y = reportYear(year);
        Integer mo = month != null && month >= 1 && month <= 12 ? month : null;
        return switch (kind) {
            case "yearly" -> reports.yearly(y);
            case "member" -> member == null ? null : reports.member(member);
            case "coy" -> reports.coy(y, mo);
            case "type" -> reports.type(y, mo);
            default -> reports.monthly(YearMonth.of(y, mo == null ? LocalDate.now().getMonthValue() : mo));
        };
    }

    /** Permissions and counts for the tabs on every leave page; returns canMonitor. */
    private boolean nav(Model model) {
        boolean canApply = authz.isAccess("leave", "ADD");
        boolean canApprove = authz.isAccess("leave", "EDIT");
        boolean canJoin = authz.isAccess("leave-joining", "EDIT");
        boolean canMonitor = canApprove || canJoin || authz.isAccess("leave-monitor", "VIEW");
        model.addAttribute("canApply", canApply);
        model.addAttribute("canApprove", canApprove);
        model.addAttribute("canJoin", canJoin);
        model.addAttribute("canMonitor", canMonitor);
        model.addAttribute("canSetBalance", authz.isAccess("leave-balance", "EDIT"));
        if (canMonitor) {
            model.addAttribute("pendingCount", leaveService.pendingCount());
            model.addAttribute("requestCount", leaveService.pendingRequestCount());
            model.addAttribute("overdueCount", (long) leaveService.overdue().size());
        }
        return canMonitor;
    }

    private List<RequestRow> requestRows() {
        List<LeaveEvent> requests = leaveService.pendingRequests();
        Map<Long, Row> rows = new HashMap<>();
        List<LeaveApplication> leaves = requests.stream().map(e -> leaveService.find(e.getLeaveId())).filter(Objects::nonNull).toList();
        reports.rows(leaves).forEach(r -> rows.put(r.leave().getId(), r));
        return requests.stream().filter(e -> rows.containsKey(e.getLeaveId())).map(e -> new RequestRow(e, rows.get(e.getLeaveId()))).toList();
    }

    private List<JoiningRow> joiningRows() {
        List<LeaveEvent> list = leaveService.joinings();
        Map<Long, Row> rows = new HashMap<>();
        List<LeaveApplication> leaves = list.stream().map(LeaveEvent::getLeaveId).distinct()
                .map(leaveService::find).filter(Objects::nonNull).toList();
        reports.rows(leaves).forEach(r -> rows.put(r.leave().getId(), r));
        return list.stream().filter(e -> rows.containsKey(e.getLeaveId())).map(e -> new JoiningRow(e, rows.get(e.getLeaveId()))).toList();
    }

    /** The member's balances of the types that have an entitlement (shown on the apply form). */
    private List<LeaveBalanceService.Balance> balancesSet(Long userId) {
        return balanceService.balances(userId, LocalDate.now().getYear()).stream().filter(LeaveBalanceService.Balance::isSet).toList();
    }

    private static List<Integer> years() {
        int now = LocalDate.now().getYear();
        List<Integer> out = new ArrayList<>();
        for (int y = now + 1; y >= Math.max(2026, now - 5); y--) out.add(y);
        return out;
    }

    /**
     * Message and redirect after an action: back = "detail" goes to the application's page, a tab name to that tab,
     * anything else to the default tab (only these, so the redirect cannot be pointed elsewhere).
     */
    private String done(String error, String success, String back, String defaultTab, Long leaveId, RedirectAttributes redirect) {
        redirect.addFlashAttribute("flash", error == null ? success : error);
        redirect.addFlashAttribute("flashOk", error == null);
        if ("detail".equals(back) && leaveId != null) return "redirect:/leave/" + leaveId;
        return "redirect:/leave?tab=" + (back != null && TABS.contains(back) ? back : defaultTab);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private AuthUser currentUser() {
        return authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
    }

    private Actor actor() {
        AuthUser user = currentUser();
        String number = user.getBaNo() != null && !user.getBaNo().isBlank() ? user.getBaNo() : user.getUsername();
        return new Actor(user.getId(), user.getFullName(), dashboardService.rankLabel(user.getRankId()), number);
    }
}
