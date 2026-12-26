package ums.module.complaint;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A complaint or an advice from a JCO or soldier. Anonymous to everyone except SUPERADMIN: userId is kept only so the
 * member can follow their own submissions and SUPERADMIN can see who wrote it. ComplaintService never hands it to
 * anyone else.
 */
@Entity
@Table(name = "complaint")
public class Complaint {

    public enum Kind {
        COMPLAINT("Complain", "অভিযোগ"), ADVICE("Advice", "পরামর্শ");

        private final String label;
        private final String bnLabel;

        Kind(String label, String bnLabel) { this.label = label; this.bnLabel = bnLabel; }

        public String getLabel() { return label; }
        public String getBnLabel() { return bnLabel; }
    }

    public enum Status {
        NEW("New"), SEEN("Seen"), ACTION_TAKEN("Action taken"), CLOSED("Closed");

        private final String label;

        Status(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 20)
    private Kind kind;

    /** Optional. */
    @Column(name = "subject", length = 150)
    private String subject;

    @Column(name = "message", nullable = false, length = 2000)
    private String message;

    /** Who wrote it: shown to SUPERADMIN only. */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status = Status.NEW;

    /** Reply from an officer / Admin, shown to the member. */
    @Column(name = "response", length = 1000)
    private String response;

    @Column(name = "responded_by", length = 100)
    private String respondedBy;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Kind getKind() { return kind; }
    public void setKind(Kind kind) { this.kind = kind; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getResponse() { return response; }
    public void setResponse(String response) { this.response = response; }
    public String getRespondedBy() { return respondedBy; }
    public void setRespondedBy(String respondedBy) { this.respondedBy = respondedBy; }
    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
}
