package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ums.model.GalleryPhoto;
import ums.model.GalleryPhotoFile;
import ums.repo.GalleryPhotoFileRepository;
import ums.repo.GalleryPhotoRepository;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Unit photo gallery: photos kept in the database only (not in the repository). Uploads are made smaller
 * (at most 1600 px, JPEG) with a 480 px thumbnail; sort order 1 comes first in the gallery and the dashboard slideshow.
 */
@Service("galleryService")
public class GalleryService {

    public static final int MAX_SIDE = 1600;
    public static final int THUMB_SIDE = 480;
    public static final int MAX_FILES = 30;

    @Autowired
    private GalleryPhotoRepository photos;
    @Autowired
    private GalleryPhotoFileRepository files;

    @Transactional(readOnly = true)
    public List<GalleryPhoto> all() {
        return photos.findAllByOrderBySortOrderAscIdAsc();
    }

    /** The dashboard slideshow, in order. */
    @Transactional(readOnly = true)
    public List<GalleryPhoto> slides() {
        return photos.findByOnDashboardTrueOrderBySortOrderAscIdAsc();
    }

    @Transactional(readOnly = true)
    public Optional<GalleryPhotoFile> file(Long id) {
        return files.findById(id);
    }

    /** Adds the photos at the end, in the order given; returns how many were added or throws with a message. */
    @Transactional
    public int upload(List<MultipartFile> uploads, String caption, String userName) {
        List<MultipartFile> list = new ArrayList<>();
        if (uploads != null) for (MultipartFile f : uploads) if (f != null && !f.isEmpty()) list.add(f);
        if (list.isEmpty()) throw new IllegalArgumentException("Choose one or more photos.");
        if (list.size() > MAX_FILES) throw new IllegalArgumentException("At most " + MAX_FILES + " photos at once.");
        String cap = clean(caption, 300);
        int order = photos.maxSortOrder();
        for (MultipartFile f : list) {
            BufferedImage img;
            try {
                img = ImageIO.read(new ByteArrayInputStream(f.getBytes()));
            } catch (IOException e) {
                img = null;
            }
            if (img == null) {
                throw new IllegalArgumentException("\"" + f.getOriginalFilename() + "\" is not a JPG or PNG photo.");
            }
            BufferedImage size = scale(img, MAX_SIDE);
            byte[] shown = jpeg(size, 0.85f);
            byte[] thumb = jpeg(scale(img, THUMB_SIDE), 0.8f);

            GalleryPhoto p = new GalleryPhoto();
            p.setCaption(cap);
            p.setSortOrder(++order);
            p.setOnDashboard(true);
            p.setWidth(size.getWidth());
            p.setHeight(size.getHeight());
            p.setSizeBytes((long) shown.length);
            p.setUploadedByName(userName);
            p.setCreatedAt(LocalDateTime.now());
            photos.save(p);

            GalleryPhotoFile file = new GalleryPhotoFile();
            file.setPhotoId(p.getId());
            file.setContentType("image/jpeg");
            file.setData(shown);
            file.setThumb(thumb);
            files.save(file);
        }
        return list.size();
    }

    /** Caption, dashboard flag and place (1 = first; the others move to make room). Returns an error or null. */
    @Transactional
    public String update(Long id, String caption, boolean onDashboard, Integer position) {
        GalleryPhoto p = photos.findById(id).orElse(null);
        if (p == null) return "Photo not found.";
        p.setCaption(clean(caption, 300));
        p.setOnDashboard(onDashboard);
        photos.save(p);
        if (position != null) move(p, position);
        return null;
    }

    @Transactional
    public String moveBy(Long id, int delta) {
        GalleryPhoto p = photos.findById(id).orElse(null);
        if (p == null) return "Photo not found.";
        List<GalleryPhoto> list = photos.findAllByOrderBySortOrderAscIdAsc();
        move(p, list.indexOf(p) + 1 + delta);
        return null;
    }

    @Transactional
    public String delete(Long id) {
        GalleryPhoto p = photos.findById(id).orElse(null);
        if (p == null) return "Photo not found.";
        files.deleteById(id);
        photos.delete(p);
        renumber(photos.findAllByOrderBySortOrderAscIdAsc());
        return null;
    }

    /** Puts the photo at a 1-based place and numbers all photos 1, 2, 3, ... */
    private void move(GalleryPhoto p, int position) {
        List<GalleryPhoto> list = new ArrayList<>(photos.findAllByOrderBySortOrderAscIdAsc());
        list.removeIf(x -> x.getId().equals(p.getId()));
        int at = Math.max(0, Math.min(list.size(), position - 1));
        list.add(at, p);
        renumber(list);
    }

    private void renumber(List<GalleryPhoto> list) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getSortOrder() != i + 1) {
                list.get(i).setSortOrder(i + 1);
                photos.save(list.get(i));
            }
        }
    }

    /** Fits the image in maxSide x maxSide on white (no upscaling). Also used by UnitTaskService for completion photos. */
    static BufferedImage scale(BufferedImage src, int maxSide) {
        int w = src.getWidth(), h = src.getHeight();
        double f = Math.min(1.0, (double) maxSide / Math.max(w, h));
        int nw = Math.max(1, (int) Math.round(w * f)), nh = Math.max(1, (int) Math.round(h * f));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, nw, nh);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    /** JPEG bytes at the given quality (0-1). Also used by UnitTaskService. */
    static byte[] jpeg(BufferedImage img, float quality) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.setOutput(ios);
            writer.write(null, new IIOImage(img, null, null), param);
            writer.dispose();
            ios.flush();
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not save the photo.", e);
        }
    }

    private static String clean(String s, int max) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return null;
        return t.length() > max ? t.substring(0, max) : t;
    }
}
