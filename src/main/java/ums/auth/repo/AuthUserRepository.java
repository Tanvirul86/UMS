package ums.auth.repo;

import ums.auth.model.AuthUser;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;

public interface AuthUserRepository extends JpaRepository<AuthUser, Long> {

    /** Dashboard: enabled personnel per rank id, as [rankId, count] rows (no photo/signature columns are loaded). */
    @Query("select u.rankId, count(u) from AuthUser u where u.enabled = true group by u.rankId")
    List<Object[]> countEnabledGroupByRankId();

    /** Dashboard: [id, fullName] rows for the given user ids. */
    @Query("select u.id, u.fullName from AuthUser u where u.id in :ids")
    List<Object[]> findNamesByIdIn(@Param("ids") Collection<Long> ids);


    List<AuthUser> findByOrganizationId(Long id);

    List<AuthUser> findByCreatedBy(Long id);
    Page<AuthUser> findByCreatedBy(Long id, Pageable pageable);

    AuthUser findByUsername(String username);

    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Modifying
    @Query("update AuthUser u set u.failedAttempt = 0 where u.id = :id and u.failedAttempt > 0")
    int clearFailedAttempts(@Param("id") Long id);

    //For Not Availed
//    AuthUser findByOwnOrganizationIdAndAppointmentId(Long OwnOrganizationId, Long AppointmentId);

//    @Query(value = "SELECT ROUND(u.`ID`,0) AS ID, r.`AUTHORITY` AS Role, u.`USERNAME` AS  'Name', u.`FULL_NAME` AS 'FullName', s.`name` AS 'ServiceName', rank.`name` AS 'RankName', u.`MOBILE`\n" +
//            "FROM `auth_user` u\n" +
//            "LEFT JOIN `auth_user_auth_role` ur ON ur.`AUTH_USER_ID`=u.`ID`\n" +
//            "LEFT JOIN `auth_role` r ON ur.`AUTH_ROLE_ID`=r.`ID`\n" +
//            "LEFT JOIN `service` s ON u.`SERVICE_ID`=s.`id`\n" +
//            "LEFT JOIN `rank` rank ON u.`RANK_ID`=rank.`id`", nativeQuery = true)
//    List<Object> getUserList();


//    @Query(value="select au.* from auth_user au where au.`organization_id`=?1 OR (au.`own_organization_id`=?2 and au.`appointment_id`=?3)", nativeQuery=true)
//    List<AuthUser> findByOuterOrganizationAuthority(Long orgId, Long ownOrgId, Long appointmentId);
     AuthUser findByOwnOrganizationIdAndAppointmentId(Long ownOrgId, Long appointmentId);

    List<AuthUser> findByOrganizationIdAndAuthorityIdIsNotNull(Long id);

    List<AuthUser> findByEnabledTrue();

}
