package ums.controller.module;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import ums.service.MemberPhotoService;

import java.util.concurrent.TimeUnit;

/** A member's profile photo, small, for the dashboard's top performer pop-ups (MemberPhotoService decides who may see it). */
@Controller
public class MemberPhotoController {

    @Autowired
    private MemberPhotoService photos;

    @GetMapping("/member-photo/{userId}")
    public ResponseEntity<byte[]> photo(@PathVariable Long userId) {
        return photos.photo(userId)
                .map(b -> ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                        .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate()).body(b))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
