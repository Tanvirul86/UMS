package ums.module.manpower;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A member's personal record from the master sheet (MasterSheetService), shown as their biodata on Manpower State:
 * district, mobile numbers, family member, marital status, next of kin, children, dates of birth, enrolment and unit
 * joining, blood group, special course, punishment and Cat C. Same id as the user. Values are kept as the sheet has them.
 */
@Entity
@Table(name = "member_bio")
public class MemberBio {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "father_name", length = 100) private String fatherName;
    @Column(name = "district", length = 60) private String district;
    @Column(name = "mobile", length = 30) private String mobile;
    @Column(name = "mobile2", length = 30) private String mobile2;
    @Column(name = "family_member") private Boolean familyMember;
    @Column(name = "marital_status", length = 30) private String maritalStatus;
    @Column(name = "nok", length = 100) private String nok;
    @Column(name = "children", length = 30) private String children;
    @Column(name = "birth_date", length = 20) private String birthDate;
    @Column(name = "enrolment_date", length = 20) private String enrolmentDate;
    @Column(name = "unit_join_date", length = 20) private String unitJoinDate;
    @Column(name = "blood_group", length = 10) private String bloodGroup;
    @Column(name = "civil_edn", length = 40) private String civilEdn;
    @Column(name = "spl_course", length = 300) private String splCourse;
    @Column(name = "punishment") private Boolean punishment;
    @Column(name = "punishment_details", length = 4000) private String punishmentDetails;
    @Column(name = "cat_c", length = 300) private String catC;
    @Column(name = "updated_at") private LocalDateTime updatedAt;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getFatherName() { return fatherName; }
    public void setFatherName(String fatherName) { this.fatherName = fatherName; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getMobile2() { return mobile2; }
    public void setMobile2(String mobile2) { this.mobile2 = mobile2; }
    public Boolean getFamilyMember() { return familyMember; }
    public void setFamilyMember(Boolean familyMember) { this.familyMember = familyMember; }
    public String getMaritalStatus() { return maritalStatus; }
    public void setMaritalStatus(String maritalStatus) { this.maritalStatus = maritalStatus; }
    public String getNok() { return nok; }
    public void setNok(String nok) { this.nok = nok; }
    public String getChildren() { return children; }
    public void setChildren(String children) { this.children = children; }
    public String getBirthDate() { return birthDate; }
    public void setBirthDate(String birthDate) { this.birthDate = birthDate; }
    public String getEnrolmentDate() { return enrolmentDate; }
    public void setEnrolmentDate(String enrolmentDate) { this.enrolmentDate = enrolmentDate; }
    public String getUnitJoinDate() { return unitJoinDate; }
    public void setUnitJoinDate(String unitJoinDate) { this.unitJoinDate = unitJoinDate; }
    public String getBloodGroup() { return bloodGroup; }
    public void setBloodGroup(String bloodGroup) { this.bloodGroup = bloodGroup; }
    public String getCivilEdn() { return civilEdn; }
    public void setCivilEdn(String civilEdn) { this.civilEdn = civilEdn; }
    public String getSplCourse() { return splCourse; }
    public void setSplCourse(String splCourse) { this.splCourse = splCourse; }
    public Boolean getPunishment() { return punishment; }
    public void setPunishment(Boolean punishment) { this.punishment = punishment; }
    public String getPunishmentDetails() { return punishmentDetails; }
    public void setPunishmentDetails(String punishmentDetails) { this.punishmentDetails = punishmentDetails; }
    public String getCatC() { return catC; }
    public void setCatC(String catC) { this.catC = catC; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
