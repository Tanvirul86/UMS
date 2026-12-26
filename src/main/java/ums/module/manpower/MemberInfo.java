package ums.module.manpower;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Unit details of a member that the user account does not hold: company (coy), trade and special skill. Same id as the
 * user. Coy, trade and skill come from the master sheet (MasterSheetService); coy and trade can also be set on Manpower.
 */
@Entity
@Table(name = "member_info")
public class MemberInfo {

    @Id
    @Column(name = "user_id")
    private Long userId;

    /** BHQ, HQ, OP, RDO or EME (ManpowerService.COYS). */
    @Column(name = "coy", length = 30)
    private String coy;

    @Column(name = "trade", length = 30)
    private String trade;

    /** Special skill from the master sheet ("SPL SKILL"), e.g. "GOOD OPERATOR, FOOTBALL". */
    @Column(name = "skill", length = 300)
    private String skill;
    /** Left out of the automatic duty allotment (e.g. permanently employed elsewhere). Null = not exempt. */
    @Column(name = "duty_exempt")
    private Boolean dutyExempt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getCoy() { return coy; }
    public void setCoy(String coy) { this.coy = coy; }
    public String getTrade() { return trade; }
    public void setTrade(String trade) { this.trade = trade; }
    public String getSkill() { return skill; }
    public void setSkill(String skill) { this.skill = skill; }
    public boolean isDutyExempt() { return Boolean.TRUE.equals(dutyExempt); }
    public void setDutyExempt(boolean dutyExempt) { this.dutyExempt = dutyExempt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
