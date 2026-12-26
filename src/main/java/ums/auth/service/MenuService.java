package ums.auth.service;

import ums.auth.model.Menu;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface MenuService {

    List<Menu> findByBnNameContaining(String bnName);

    List<Menu> findByIsActiveTrue();

//    List<Menu> findByPIdIsNullAndIsActiveTrue();
//
//    List<Menu> findByPIdIsNotNullAndIsActiveTrue();

    List<Menu> findByParentList(Long roleId);
    List<Menu> findByChildList(Long roleId);
    
    List<Menu> findByPidChildList(Long roleId,Long pId);

    List<Menu> findByParents(Long roleId);
    List<Menu> findByChilds(Long roleId);

    //Show All Head For Access Page
    List<Menu> findByIsActiveTrueAndPIdIsNullOrderByPriorityAsc();
    //Show All Child For Access Page
    List<Menu> findByIsActiveTrueAndPIdIsNotNullOrderByPriorityAsc();

    //Show All Head For Menu Page [Index Page]
    Page<Menu> findByPIdIsNullOrderByPriorityAsc(Pageable pageable);
    //Show All Child For Menu Page  [Index Page]
    List<Menu> findByPIdIsNotNullOrderByPriorityAsc();


    //region Default Method
    List<Menu> findAll();

    Menu findById(Long id);

    Menu save(Menu menu);

    void delete(Long id);
    //endregion
}
