package ums.module.gallery;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** One photo of the unit gallery (the image bytes are in GalleryPhotoFile, so lists stay light). */
@Entity
@Table(name = "gallery_photo")
public class GalleryPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "caption", length = 300)
    private String caption;

    /** Place in the gallery and the slideshow: 1 comes first. */
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** Shown in the dashboard slideshow. */
    @Column(name = "on_dashboard", nullable = false)
    private boolean onDashboard = true;

    @Column(name = "width")
    private Integer width;

    @Column(name = "height")
    private Integer height;

    @Column(name = "size_bytes")
    private Long sizeBytes;

    @Column(name = "uploaded_by_name", length = 150)
    private String uploadedByName;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public boolean isOnDashboard() { return onDashboard; }
    public void setOnDashboard(boolean onDashboard) { this.onDashboard = onDashboard; }
    public Integer getWidth() { return width; }
    public void setWidth(Integer width) { this.width = width; }
    public Integer getHeight() { return height; }
    public void setHeight(Integer height) { this.height = height; }
    public Long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(Long sizeBytes) { this.sizeBytes = sizeBytes; }
    public String getUploadedByName() { return uploadedByName; }
    public void setUploadedByName(String uploadedByName) { this.uploadedByName = uploadedByName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
