package ums.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ums.model.Notification;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop15ByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    long countByUserIdAndReadFalse(Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Notification n set n.read = true where n.userId = :userId and n.read = false")
    int markAllRead(@Param("userId") Long userId);

    /**
     * Enabled users who may decide requests of a module: their role has EDIT on the menu with this url
     * ("outpass" == "/outpass"), or they are SUPERADMIN or ADMIN (who may do everything).
     */
    @Query(value = "SELECT DISTINCT u.ID FROM auth_user u JOIN auth_user_auth_role x ON x.AUTH_USER_ID = u.ID "
            + "WHERE u.ENABLED = TRUE AND ("
            + " x.AUTH_ROLE_ID IN (SELECT a.role_id FROM access a JOIN menu m ON m.id = a.form_id JOIN `action` act ON act.id = a.action_id "
            + "   WHERE TRIM(LEADING '/' FROM TRIM(m.url)) = :url AND UPPER(act.en_name) = 'EDIT' AND a.status = TRUE)"
            + " OR x.AUTH_ROLE_ID IN (SELECT r.ID FROM auth_role r WHERE r.AUTHORITY IN ('SUPERADMIN', 'ADMIN')))", nativeQuery = true)
    List<Long> findApproverIds(@Param("url") String url);
}
