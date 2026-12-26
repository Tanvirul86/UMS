package ums.module.manpower;

import ums.auth.model.AuthUser;
import ums.auth.repo.AuthUserRepository;
import ums.module.gallery.GalleryService;
import ums.module.performance.CourseResultService;
import ums.module.task.UnitTaskService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.Optional;

/**
 * Profile photos for the Performance module's top performer pop-ups: the photo the member uploaded on their profile
 * (a data URL in AuthUser.photos), made a small JPEG. Who may get one: the member, the officer level and the Trg Clk
 * (the people who open Performance).
 */
@Service
public class MemberPhotoService {

    private static final int SIDE = 320;

    @Autowired
    private AuthUserRepository users;
    @Autowired
    private CourseResultService courses;
    @Autowired
    private UnitTaskService tasks;

    /** The member's photo as a JPEG, or empty when there is none or the signed-in user may not see it. */
    @Transactional(readOnly = true)
    public Optional<byte[]> photo(Long userId) {
        if (!maySee(userId)) return Optional.empty();
        AuthUser u = users.findById(userId).orElse(null);
        if (u == null || u.getPhotos() == null) return Optional.empty();
        String data = u.getPhotos().trim();
        int comma = data.indexOf(',');
        if (!data.startsWith("data:image") || comma < 0) return Optional.empty();
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(Base64.getMimeDecoder().decode(data.substring(comma + 1))));
            if (img == null) return Optional.empty();
            return Optional.of(GalleryService.jpeg(GalleryService.scale(img, SIDE), 0.85f));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private boolean maySee(Long userId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        AuthUser me = users.findByUsername(auth.getName());
        if (me == null) return false;
        return me.getId().equals(userId) || tasks.isOfficerLevel(me) || courses.canCurrentUserEnter();
    }
}
