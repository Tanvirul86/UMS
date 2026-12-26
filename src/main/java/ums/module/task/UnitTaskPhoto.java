package ums.module.task;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A photo the assignee adds with the completion report (JPEG, at most 1600 px, with a 480 px thumbnail). Seen by
 * whoever can open the task: the assignee, the officer who gave it and the officer level.
 */
@Entity
@Table(name = "unit_task_photo", indexes = @Index(name = "ix_unit_task_photo_task", columnList = "task_id"))
public class UnitTaskPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "content_type", nullable = false, length = 40)
    private String contentType;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "data", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] data;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "thumb", columnDefinition = "MEDIUMBLOB")
    private byte[] thumb;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }

    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }

    public byte[] getData() { return data; }
    public void setData(byte[] data) { this.data = data; }

    public byte[] getThumb() { return thumb; }
    public void setThumb(byte[] thumb) { this.thumb = thumb; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
