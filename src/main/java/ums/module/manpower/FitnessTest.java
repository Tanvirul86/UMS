package ums.module.manpower;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * One member's result in one physical test of a year (FitnessTestService): IPFT twice a year (1st and 2nd bi-annual)
 * and RET once a year.
 */
@Entity
@Table(name = "fitness_test",
        uniqueConstraints = @UniqueConstraint(name = "uk_fitness_test", columnNames = {"user_id", "test_year", "test"}))
public class FitnessTest {

    /** The tests of a year, in page order. */
    public enum Test {
        IPFT_1("IPFT 1st Bi-Annual"), IPFT_2("IPFT 2nd Bi-Annual"), RET("RET");

        private final String label;

        Test(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    public enum Result {
        PASS("Pass"), FAIL("Fail"), EXCUSED("Excused");

        private final String label;

        Result(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "test_year", nullable = false)
    private Integer year;

    @Enumerated(EnumType.STRING)
    @Column(name = "test", nullable = false, length = 10, columnDefinition = "varchar(10)")
    private Test test;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 10, columnDefinition = "varchar(10)")
    private Result result;

    /** Marks, class or a note, as the Trg Clk writes it. */
    @Column(name = "remark", length = 100)
    private String remark;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }
    public Test getTest() { return test; }
    public void setTest(Test test) { this.test = test; }
    public Result getResult() { return result; }
    public void setResult(Result result) { this.result = result; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
