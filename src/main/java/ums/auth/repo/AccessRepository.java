package ums.auth.repo;

import ums.auth.model.Access;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AccessRepository extends JpaRepository<Access, Long> {
    List<Access> findByRoleIdOrderByFormIdAscActionIdAsc(@Param("role_id") Long roleId);

    //@Query(value = "SELECT a.* FROM `access` a LEFT JOIN `menu` m ON a.form_id=m.id LEFT JOIN `action` act ON a.`action_id`=act.`id` WHERE a.url=?2 AND a.`role_id`=?1 AND UPPER(act.`en_name`)= UPPER(?3) AND a.`status`=TRUE GROUP BY m.url ", nativeQuery = true)
    // The permission key is the Menu row's current url (not the copy stored on the access row), so the
    // sidebar (which resolves grants by menu id) and this check can never disagree after a menu url edit.
    // ?2 is passed without a leading "/"; the menu url is compared the same way ("/rank" == "rank").
    // A deactivated menu grants nothing; LIMIT 1 keeps an accidental duplicate grant from failing closed.
    @Query(value = "SELECT a.* FROM `access` a INNER JOIN `menu` m ON a.form_id=m.id INNER JOIN `action` act ON a.`action_id`=act.`id` WHERE TRIM(LEADING '/' FROM TRIM(m.url))=?2 AND COALESCE(m.`is_active`, TRUE)=TRUE AND a.`role_id`=?1 AND UPPER(act.`en_name`)= UPPER(?3) AND a.`status`=TRUE ORDER BY a.id LIMIT 1", nativeQuery = true)
    Access findByRoleIdAndUrlAndActionEnName(Long roleId, String url, String actionEnName);

    // Menu ids the role may open (VIEW granted); drives sidebar visibility.
    @Query(value = "SELECT DISTINCT a.form_id FROM `access` a INNER JOIN `action` act ON a.`action_id`=act.`id` WHERE a.`role_id`=?1 AND a.`status`=TRUE AND UPPER(act.`en_name`)='VIEW'", nativeQuery = true)
    List<Long> findViewFormIdsByRoleId(Long roleId);

    @Query(value = "SELECT a.* FROM access a WHERE a.status = TRUE GROUP BY a.form_id ", nativeQuery = true)
    List<Access> findByStatusTrueGroupByFormId();


    @Query(value = "SELECT a.* FROM menu m INNER JOIN access a ON m.id=a.form_id WHERE a.`role_id`=?1 AND m.`p_id` IS NULL AND a.`status`=TRUE GROUP BY a.form_id ORDER BY m.`priority` ASC ", nativeQuery = true)
    List<Access> findByParentList(Long roleId);

    @Query(value = "SELECT a.* FROM menu m INNER JOIN access a ON m.id=a.form_id WHERE a.`role_id`=?1 AND m.`p_id` IS NOT NULL AND a.`status`=TRUE GROUP BY a.form_id ORDER BY m.`priority` ASC ", nativeQuery = true)
    List<Access> findByChildList(Long roleId);

    List<Access> findByRoleIdAndStatusTrueOrderByFormIdAsc(@Param("role_id") Long roleId);

    List<Access> findByRoleIdAndFormIdAndActionId(Long roleId, Long formId, Long actionId);
}
