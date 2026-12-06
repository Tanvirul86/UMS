package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ums.model.UnitDocument;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.UnitDocumentService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Top-bar menu that opens a PDF kept in the database (unit_document): TO&amp;E (/toe). Sig Eqpt and the Officers
 * List are now kept as data (SigEqptController, OfficerRollController); their earlier PDFs stay readable at
 * /sig-eqpt/pdf and /officers/pdf. /{doc} opens the PDF in the browser; /{doc}/manage shows what is stored and, with EDIT on that
 * menu, uploads a new PDF. The path is both the document code and the Access permission key.
 */
@Controller
public class UnitDocumentController {

    /** Document code (= menu url) -> page title. */
    private static final Map<String, String> TITLES = Map.of(
            "toe", "TO&E",
            "officers", "Officers List",
            "sig-eqpt", "Sig Eqpt");

    @Autowired
    private UnitDocumentService documentService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    /** The PDF itself (shown by the browser's PDF viewer); the manage page when none is uploaded yet. */
    @PreAuthorize("@userAuthorizationService.isAccess(#doc,'VIEW')")
    @GetMapping({"/{doc:toe}", "/{doc:sig-eqpt|officers}/pdf"})
    public ResponseEntity<byte[]> open(@PathVariable("doc") String doc, @RequestParam(defaultValue = "false") boolean download) {
        UnitDocument file = documentService.get(doc).orElse(null);
        if (file == null) {
            URI manage = ServletUriComponentsBuilder.fromCurrentContextPath().path("/" + doc + "/manage").build().toUri();
            return ResponseEntity.status(302).location(manage).build();
        }
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(file.getFileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(file.getData());
    }

    @PreAuthorize("@userAuthorizationService.isAccess(#doc,'VIEW')")
    @GetMapping("/{doc:toe}/manage")
    public String manage(@PathVariable("doc") String doc, Model model) {
        model.addAttribute("code", doc);
        model.addAttribute("title", TITLES.get(doc));
        model.addAttribute("file", documentService.get(doc).orElse(null));
        model.addAttribute("canEdit", authz.isAccess(doc, "EDIT"));
        return "document/manage";
    }

    @PreAuthorize("@userAuthorizationService.isAccess(#doc,'EDIT')")
    @PostMapping("/{doc:toe}/manage")
    public String upload(@PathVariable("doc") String doc, @RequestParam(value = "file", required = false) MultipartFile file,
                         RedirectAttributes redirect) {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        String name = rank == null ? user.getFullName() : rank + " " + user.getFullName();
        String error = documentService.savePdf(doc, file, user.getId(), name);
        redirect.addFlashAttribute("flash", error == null ? TITLES.get(doc) + " uploaded." : error);
        redirect.addFlashAttribute("flashOk", error == null);
        return "redirect:/" + doc + "/manage";
    }
}
