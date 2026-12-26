package ums.module.officers;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One officer of the nominal roll (নামীয় তালিকা - অফিসার). section: POSTED (the unit's officers), ATTACHED (অস্থায়ী
 * সংযুক্তি) or EXTRA (অতিরিক্ত জনবল). An officer posted out stays here with status OUT (history) and leaves the roll.
 */
@Entity
@Table(name = "officer_entry", indexes = @Index(name = "ix_officer_entry_list", columnList = "status, section, seq"))
public class OfficerEntry {

    public enum Section { POSTED, ATTACHED, EXTRA }

    public enum Status { ACTIVE, OUT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "section", nullable = false, length = 10)
    private Section section = Section.POSTED;

    @Column(name = "seq", nullable = false)
    private int seq;

    /** ব্যক্তিগত নম্বর, e.g. BA-12345 (kept in Latin digits; shown in Bangla). */
    @Column(name = "ba_no", nullable = false, length = 20)
    private String baNo;

    /** OfficerRollService.RANKS key: LTCOL, MAJ, CAPT, LT, ... */
    @Column(name = "rank_code", nullable = false, length = 10)
    private String rankCode;

    @Column(name = "name_bn", length = 200)
    private String nameBn;

    @Column(name = "name_en", length = 200)
    private String nameEn;

    /** ইউনিটে আগমনের তারিখ */
    @Column(name = "joined_on")
    private LocalDate joinedOn;

    @Column(name = "mobile", length = 100)
    private String mobile;

    @Column(name = "course", length = 100)
    private String course;

    /** নিযুক্তি */
    @Column(name = "appointment", length = 300)
    private String appointment;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 6)
    private Status status = Status.ACTIVE;

    @Column(name = "posted_out_on")
    private LocalDate postedOutOn;

    /** Where to / why, when posted out. */
    @Column(name = "out_note", length = 300)
    private String outNote;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by_name", length = 150)
    private String updatedByName;

    public String getRankBn() { return ums.module.officers.OfficerRollService.rankBn(rankCode); }
    public String getRankEn() { return ums.module.officers.OfficerRollService.rankEn(rankCode); }
    public String getBaBn() { return ums.module.officers.OfficerRollService.baBn(baNo); }
    public String getJoinedBn() { return ums.module.officers.OfficerRollService.dateBn(joinedOn); }
    public String getMobileBn() { return mobile == null ? null : ums.module.dailyorder.DailyOrderService.bn(mobile); }
    public String getPostedOutBn() { return ums.module.officers.OfficerRollService.dateBn(postedOutOn); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Section getSection() { return section; }
    public void setSection(Section section) { this.section = section; }
    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }
    public String getBaNo() { return baNo; }
    public void setBaNo(String baNo) { this.baNo = baNo; }
    public String getRankCode() { return rankCode; }
    public void setRankCode(String rankCode) { this.rankCode = rankCode; }
    public String getNameBn() { return nameBn; }
    public void setNameBn(String nameBn) { this.nameBn = nameBn; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public LocalDate getJoinedOn() { return joinedOn; }
    public void setJoinedOn(LocalDate joinedOn) { this.joinedOn = joinedOn; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getCourse() { return course; }
    public void setCourse(String course) { this.course = course; }
    public String getAppointment() { return appointment; }
    public void setAppointment(String appointment) { this.appointment = appointment; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public LocalDate getPostedOutOn() { return postedOutOn; }
    public void setPostedOutOn(LocalDate postedOutOn) { this.postedOutOn = postedOutOn; }
    public String getOutNote() { return outNote; }
    public void setOutNote(String outNote) { this.outNote = outNote; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getUpdatedByName() { return updatedByName; }
    public void setUpdatedByName(String updatedByName) { this.updatedByName = updatedByName; }
}
