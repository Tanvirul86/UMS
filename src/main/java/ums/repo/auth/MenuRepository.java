package ums.repo.auth;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ums.model.auth.Action;
import ums.model.auth.Menu;

import java.util.List;

@Repository
public interface MenuRepository extends JpaRepository<Menu, Long> {
    List<Menu> findByBnNameContaining(@Param("bn_name") String bnName);
    List<Menu> findByIsActiveTrue();
    List<Menu> findByIsActiveTrueOrderByPriorityAsc();
//    List<Menu> findByPIdIsNullAndIsActiveTrue();
//    List<Menu> findByPIdIsNotNullAndIsActiveTrue();



    @Query(value = "SELECT m.* FROM menu m INNER JOIN access a ON m.id=a.form_id WHERE a.`role_id`=?1 AND m.`p_id` IS NULL AND a.`status`=TRUE AND m.`is_hide`=FALSE GROUP BY a.form_id ORDER BY m.`priority` ASC ", nativeQuery = true)
    List<Menu> findByParentList(Long roleId);
    @Query(value = "SELECT m.* FROM menu m INNER JOIN access a ON m.id=a.form_id WHERE a.`role_id`=?1 AND m.`p_id` IS NOT NULL AND a.`status`=TRUE AND m.`is_hide`=FALSE GROUP BY a.form_id ORDER BY m.`priority` ASC ", nativeQuery = true)
    List<Menu> findByChildList(Long roleId);


    @Query(value = "SELECT m.* FROM menu m INNER JOIN access a ON m.id=a.form_id WHERE a.`role_id`=?1 AND m.`p_id` IS NULL AND a.`status`=TRUE AND m.`is_hide`=TRUE GROUP BY a.form_id ORDER BY m.`priority` ASC ", nativeQuery = true)
    List<Menu> findByParents(Long roleId);
    @Query(value = "SELECT m.* FROM menu m INNER JOIN access a ON m.id=a.form_id WHERE a.`role_id`=?1 AND m.`p_id` IS NOT NULL AND a.`status`=TRUE AND m.`is_hide`=TRUE GROUP BY a.form_id ORDER BY m.`priority` ASC ", nativeQuery = true)
    List<Menu> findByChilds(Long roleId);


    List<Menu> findByIsActiveTrueAndPIdIsNullOrderByPriorityAsc();
    List<Menu> findByIsActiveTrueAndPIdIsNotNullOrderByPriorityAsc();

    Page<Menu> findByPIdIsNullOrderByPriorityAsc(Pageable pageable);
    List<Menu> findByPIdIsNotNullOrderByPriorityAsc();
    
    @Query(value = "SELECT m.* FROM menu m INNER JOIN access a ON m.id=a.form_id WHERE a.`role_id`=?1 AND m.`p_id`=?2 AND a.`status`=TRUE AND m.`is_hide`=FALSE GROUP BY a.form_id ORDER BY m.`priority` ASC ", nativeQuery = true)
    List<Menu> findByPidChildList(Long roleId,Long pId);

    /** Gives the named top-level menu a position (Menu.POSITION_*) if it has none yet; returns the rows changed. */
    @Modifying
    @Transactional
    @Query(value = "UPDATE menu SET menu_position = ?1 WHERE p_id IS NULL AND menu_position IS NULL AND en_name = ?2", nativeQuery = true)
    int setPositionIfUnset(String position, String topLevelEnName);

}
