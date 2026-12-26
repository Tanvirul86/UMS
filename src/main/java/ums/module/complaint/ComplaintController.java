package ums.module.complaint;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.module.complaint.ComplaintService.Rights;

/**
 * Complain / Advice (menu url "complaint"). The menu opens it (complaint VIEW); what a user can do inside depends on
 * rank and role (ComplaintService.rights): JCOs and soldiers write, Admin and officers read, SUPERADMIN sees who wrote.
 */
@Controller
@RequestMapping("complaint")
public class ComplaintController {

    private static final String VIEW = "@userAuthorizationService.isAccess('complaint','VIEW')";

    @Autowired
    private ComplaintService service;

    @PreAuthorize(VIEW)
    @GetMapping
    public String index(@RequestParam(required = false) String tab,
                        @RequestParam(required = false) Complaint.Status status, Model model) {
        Rights me = service.rights();
        if (tab == null || ("all".equals(tab) && !me.canRead()) || ("mine".equals(tab) && !me.canWrite())) {
            tab = me.canRead() && !me.canWrite() ? "all" : "mine";
        }
        model.addAttribute("tab", tab);
        model.addAttribute("me", me);
        model.addAttribute("rows", "all".equals(tab) ? service.all(status) : service.mine());
        model.addAttribute("kinds", Complaint.Kind.values());
        model.addAttribute("statuses", Complaint.Status.values());
        model.addAttribute("filterStatus", status);
        model.addAttribute("maxSubject", ComplaintService.MAX_SUBJECT);
        model.addAttribute("maxMessage", ComplaintService.MAX_MESSAGE);
        model.addAttribute("maxResponse", ComplaintService.MAX_RESPONSE);
        if (me.canRead()) model.addAttribute("newCount", service.newCount());
        return "complaint/index";
    }

    @PreAuthorize(VIEW)
    @PostMapping
    public String submit(@RequestParam(required = false) Complaint.Kind kind, @RequestParam(required = false) String subject,
                         @RequestParam(required = false) String message, RedirectAttributes redirect) {
        String error = service.submit(kind, subject, message);
        redirect.addFlashAttribute("flash", error == null ? "Sent. Your name is not shown to the readers." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        if (error != null) {
            redirect.addFlashAttribute("draftKind", kind);
            redirect.addFlashAttribute("draftSubject", subject);
            redirect.addFlashAttribute("draftMessage", message);
        }
        return "redirect:/complaint?tab=mine";
    }

    @PreAuthorize(VIEW)
    @PostMapping("/{id}/respond")
    public String respond(@PathVariable Long id, @RequestParam(required = false) Complaint.Status status,
                          @RequestParam(required = false) String response, RedirectAttributes redirect) {
        String error = service.respond(id, status, response);
        redirect.addFlashAttribute("flash", error == null ? "Saved." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/complaint?tab=all#c" + id;
    }
}
