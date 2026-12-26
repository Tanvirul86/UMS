package ums.module.performance;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A member's APR (annual performance report) grade for one year, from the master sheet (MasterSheetService). */
@Entity
@Table(name = "member_apr", uniqueConstraints = @UniqueConstraint(name = "uk_member_apr_user_year", columnNames = {"user_id", "apr_year"}))
public class MemberApr {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "apr_year", nullable = false)
    private Integer year;

    /** As written in the sheet, upper case: OUTSTANDING, HIGH AVERAGE, ABOVE AVERAGE, AVERAGE, NOT APPEARED, N/A ... */
    @Column(name = "grade", length = 40, nullable = false)
    private String grade;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }
    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
