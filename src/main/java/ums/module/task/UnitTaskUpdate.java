package ums.module.task;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** One step in a task's history: given, started, progress update, edited, done or cancelled. */
@Entity
@Table(name = "unit_task_update", indexes = @Index(name = "ix_unit_task_update_task", columnList = "task_id"))
public class UnitTaskUpdate {

    public enum Kind {
        GIVEN("Given"), STARTED("Started"), UPDATE("Progress update"), EDITED("Edited"), DONE("Done"), CANCELLED("Cancelled"),
        EXTENDED("Deadline extended"), OVERDUE("Overdue");

        private final String label;

        Kind(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 12)
    private Kind kind;

    @Column(name = "progress")
    private Integer progress;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_name", length = 150)
    private String userName;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Kind getKind() { return kind; }
    public void setKind(Kind kind) { this.kind = kind; }
    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
