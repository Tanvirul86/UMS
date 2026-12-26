package ums.module.manpower;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.module.manpower.FitnessTest.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Manpower State > IPFT / RET (FitnessTestService): the results of one test of one year, coy-wise. Seen by everyone with
 * Manpower access; SuperAdmin, Admin, Trg Clk and BSM save every coy's results, a CSM and an Admin NCO their own coy's
 * (CoyAccess.tests), one coy at a time.
 */
@Controller
@RequestMapping("manpower/tests")
public class FitnessTestController {

    private static final String VIEW = "@userAuthorizationService.isAccess('manpower','VIEW')";

    @Autowired
    private FitnessTestService service;

    @PreAuthorize(VIEW)
    @GetMapping
    public String index(@RequestParam(required = false) Integer year, @RequestParam(required = false) Test test,
                        @RequestParam(required = false) String coy, Model model) {
        if (year == null || !service.years().contains(year)) year = LocalDate.now().getYear();
        if (test == null) test = LocalDate.now().getMonthValue() <= 6 ? Test.IPFT_1 : Test.IPFT_2;
        CoyAccess.Scope scope = service.scope();
        // a CSM / Admin NCO opens on their own coy
        if (coy == null && !scope.all() && scope.coy() != null) coy = scope.coy();
        model.addAttribute("board", service.board(year, test));
        model.addAttribute("years", service.years());
        model.addAttribute("tests", Test.values());
        model.addAttribute("results", FitnessTest.Result.values());
        model.addAttribute("coy", coy);
        model.addAttribute("scope", scope);
        model.addAttribute("maxRemark", FitnessTestService.MAX_REMARK);
        return "manpower/tests";
    }

    /** Saves one coy's form: fields r_{userId} (result) and m_{userId} (remark). */
    @PreAuthorize(VIEW)
    @PostMapping
    public String save(@RequestParam int year, @RequestParam Test test, @RequestParam(required = false) String coy,
                       HttpServletRequest request, RedirectAttributes redirect) {
        Map<Long, String> results = new HashMap<>();
        Map<Long, String> remarks = new HashMap<>();
        request.getParameterMap().forEach((name, values) -> {
            if (values.length == 0 || name.length() < 3) return;
            Long id = id(name.substring(2));
            if (id == null) return;
            if (name.startsWith("r_")) results.put(id, values[0]);
            else if (name.startsWith("m_")) remarks.put(id, values[0]);
        });
        int changed = service.save(year, test, results, remarks);
        redirect.addFlashAttribute("flash", changed < 0 ? "You cannot enter results."
                : changed == 0 ? "No change." : "Saved " + changed + (changed == 1 ? " result." : " results."));
        redirect.addFlashAttribute("flashOk", changed >= 0);
        redirect.addAttribute("year", year);
        redirect.addAttribute("test", test);
        if (coy != null && !coy.isBlank()) redirect.addAttribute("coy", coy);
        return "redirect:/manpower/tests";
    }

    private static Long id(String s) {
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
