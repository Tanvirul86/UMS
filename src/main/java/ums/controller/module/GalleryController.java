package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ums.model.GalleryPhoto;
import ums.model.GalleryPhotoFile;
import ums.model.auth.AuthUser;
import ums.service.DashboardService;
import ums.service.GalleryService;
import ums.service.auth.AuthUserService;
import ums.service.auth.UserAuthorizationService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Photo Gallery (menu url "gallery"): VIEW = see the photos (and the dashboard slideshow), EDIT = upload, caption,
 * order and delete. Photos are kept in the database only.
 */
@Controller
@RequestMapping("gallery")
public class GalleryController {

    @Autowired
    private GalleryService galleryService;
    @Autowired
    private UserAuthorizationService authz;
    @Autowired
    private AuthUserService authUserService;
    @Autowired
    private DashboardService dashboardService;

    @PreAuthorize("@userAuthorizationService.isAccess('gallery','VIEW')")
    @GetMapping
    public String index(Model model) {
        List<GalleryPhoto> photos = galleryService.all();
        List<Map<String, Object>> viewer = new ArrayList<>();
        for (GalleryPhoto p : photos) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId());
            m.put("caption", p.getCaption());
            viewer.add(m);
        }
        model.addAttribute("photos", photos);
        model.addAttribute("viewer", viewer);
        model.addAttribute("canEdit", authz.isAccess("gallery", "EDIT"));
        return "gallery/index";
    }

    /** The photo (thumb=true: the small copy). Anyone signed in may load it: the dashboard slideshow uses it. */
    @GetMapping("/{id}/img")
    public ResponseEntity<byte[]> image(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean thumb) {
        GalleryPhotoFile f = galleryService.file(id).orElse(null);
        if (f == null) return ResponseEntity.notFound().build();
        byte[] bytes = thumb && f.getThumb() != null ? f.getThumb() : f.getData();
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(bytes);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('gallery','EDIT')")
    @PostMapping("/upload")
    public String upload(@RequestParam(value = "files", required = false) List<MultipartFile> files,
                         @RequestParam(required = false) String caption, RedirectAttributes redirect) {
        try {
            int n = galleryService.upload(files, caption, actorName());
            return flash(redirect, null, n == 1 ? "1 photo added." : n + " photos added.");
        } catch (IllegalArgumentException e) {
            return flash(redirect, e.getMessage(), null);
        }
    }

    @PreAuthorize("@userAuthorizationService.isAccess('gallery','EDIT')")
    @PostMapping("/{id}/edit")
    public String edit(@PathVariable Long id, @RequestParam(required = false) String caption,
                       @RequestParam(defaultValue = "false") boolean onDashboard,
                       @RequestParam(required = false) Integer position, RedirectAttributes redirect) {
        return flash(redirect, galleryService.update(id, caption, onDashboard, position), "Photo saved.");
    }

    @PreAuthorize("@userAuthorizationService.isAccess('gallery','EDIT')")
    @PostMapping("/{id}/move")
    public String move(@PathVariable Long id, @RequestParam int by, RedirectAttributes redirect) {
        return flash(redirect, galleryService.moveBy(id, by < 0 ? -1 : 1), null);
    }

    @PreAuthorize("@userAuthorizationService.isAccess('gallery','EDIT')")
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        return flash(redirect, galleryService.delete(id), "Photo deleted.");
    }

    private String flash(RedirectAttributes redirect, String error, String success) {
        if (error != null || success != null) {
            redirect.addFlashAttribute("flash", error == null ? success : error);
            redirect.addFlashAttribute("flashOk", error == null);
        }
        return "redirect:/gallery";
    }

    private String actorName() {
        AuthUser user = authUserService.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
        String rank = dashboardService.rankLabel(user.getRankId());
        return rank == null ? user.getFullName() : rank + " " + user.getFullName();
    }
}
