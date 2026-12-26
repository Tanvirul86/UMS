package ums.module.performance;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A member's result on a course, entered by the Trg Clk (CourseResultService). The result gives a rating point
 * (Result.points) that counts in the member's overall rating with the task ratings (TaskPerformanceService).
 */
@Entity
@Table(name = "course_result", indexes = @Index(name = "idx_course_result_user", columnList = "user_id"))
public class CourseResult {

    /** Course result and its rating point: a position or an A gets 5, B+ 4.5, B 4, C 3, D 2, F 1. */
    public enum Result {
        FIRST("1st", 5.0), SECOND("2nd", 5.0), THIRD("3rd", 5.0), A("A", 5.0),
        B_PLUS("B+", 4.5), B("B", 4.0), C("C", 3.0), D("D", 2.0), F("F", 1.0);

        private final String label;
        private final double points;

        Result(String label, double points) {
            this.label = label;
            this.points = points;
        }

        public String getLabel() { return label; }
        public double getPoints() { return points; }
        /** 1st / 2nd / 3rd. */
        public boolean isPosition() { return this == FIRST || this == SECOND || this == THIRD; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** "rank name (army no)" when entered, so the list reads the same after a promotion. */
    @Column(name = "member_name", length = 160, nullable = false)
    private String memberName;

    @Column(name = "course_name", length = 150, nullable = false)
    private String courseName;

    @Column(name = "institution", length = 150)
    private String institution;

    /** The date the course ended (result date). */
    @Column(name = "completed_on", nullable = false)
    private LocalDate completedOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", length = 10, nullable = false)
    private Result result;

    @Column(name = "remark", length = 300)
    private String remark;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public double getPoints() { return result == null ? 0 : result.getPoints(); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getMemberName() { return memberName; }
    public void setMemberName(String memberName) { this.memberName = memberName; }
    public String getCourseName() { return courseName; }
    public void setCourseName(String courseName) { this.courseName = courseName; }
    public String getInstitution() { return institution; }
    public void setInstitution(String institution) { this.institution = institution; }
    public LocalDate getCompletedOn() { return completedOn; }
    public void setCompletedOn(LocalDate completedOn) { this.completedOn = completedOn; }
    public Result getResult() { return result; }
    public void setResult(Result result) { this.result = result; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
