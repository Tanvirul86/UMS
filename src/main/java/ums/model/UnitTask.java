package ums.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A task given to one member (officer, JCO or OR). Flow: OPEN -> IN_PROGRESS (start or a progress update) -> DONE by
 * the assignee; the giver can edit or cancel it while it is not done. Every step is kept in UnitTaskUpdate.
 */
@Entity
@Table(name = "unit_task", indexes = {
        @Index(name = "ix_unit_task_assignee", columnList = "assigned_to, status"),
        @Index(name = "ix_unit_task_creator", columnList = "created_by, status")})
public class UnitTask {

    public enum Status {
        OPEN("Open"), IN_PROGRESS("In Progress"), DONE("Done"), CANCELLED("Cancelled");

        private final String label;

        Status(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    /** The assignee's rank group, worked out from the rank when the task is given. */
    public enum Category {
        OFFICER("Officer"), JCO("JCO"), OR("OR"), NC("NC"), OTHER("Other");

        private final String label;

        Category(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    /** Declared in sort order: HIGH first. */
    public enum Priority { HIGH, MEDIUM, LOW }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "assigned_to", nullable = false)
    private Long assignedTo;

    @Column(name = "assigned_name", length = 150)
    private String assignedName;

    @Enumerated(EnumType.STRING)
    @Column(name = "assigned_category", length = 10)
    private Category assignedCategory;

    /** Percent done (0-100), set by the assignee's updates; 100 when done. */
    @Column(name = "progress")
    private Integer progress;

    /** The assignee's latest progress note. */
    @Column(name = "last_update", length = 500)
    private String lastUpdate;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_by_name", length = 150)
    private String createdByName;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 10)
    private Priority priority = Priority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 15)
    private Status status = Status.OPEN;

    /** The assignee's note when finishing (or the giver's when cancelling). */
    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public boolean isOverdue() {
        return dueDate != null && (status == Status.OPEN || status == Status.IN_PROGRESS) && dueDate.isBefore(LocalDate.now());
    }

    public boolean isActive() {
        return status == Status.OPEN || status == Status.IN_PROGRESS;
    }

    public int getProgressValue() {
        if (status == Status.DONE) return 100;
        return progress == null ? 0 : progress;
    }

    public Category getAssignedCategory() { return assignedCategory; }
    public void setAssignedCategory(Category assignedCategory) { this.assignedCategory = assignedCategory; }
    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }
    public String getLastUpdate() { return lastUpdate; }
    public void setLastUpdate(String lastUpdate) { this.lastUpdate = lastUpdate; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public String getAssignedName() { return assignedName; }
    public void setAssignedName(String assignedName) { this.assignedName = assignedName; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
}
