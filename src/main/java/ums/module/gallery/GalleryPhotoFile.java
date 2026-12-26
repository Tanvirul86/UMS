package ums.module.gallery;

import jakarta.persistence.*;

/** The image bytes of a gallery photo: the shown copy (at most 1600 px) and a small thumbnail. */
@Entity
@Table(name = "gallery_photo_file")
public class GalleryPhotoFile {

    /** Same id as the GalleryPhoto. */
    @Id
    @Column(name = "photo_id")
    private Long photoId;

    @Column(name = "content_type", nullable = false, length = 40)
    private String contentType;

    @Lob
    @Column(name = "data", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] data;

    @Lob
    @Column(name = "thumb", columnDefinition = "MEDIUMBLOB")
    private byte[] thumb;

    public Long getPhotoId() { return photoId; }
    public void setPhotoId(Long photoId) { this.photoId = photoId; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public byte[] getData() { return data; }
    public void setData(byte[] data) { this.data = data; }
    public byte[] getThumb() { return thumb; }
    public void setThumb(byte[] thumb) { this.thumb = thumb; }
}
