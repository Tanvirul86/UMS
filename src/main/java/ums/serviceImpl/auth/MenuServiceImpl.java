package ums.serviceImpl.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import ums.model.auth.Action;
import ums.model.auth.Menu;
import ums.repo.auth.ActionRepository;
import ums.repo.auth.MenuRepository;
import ums.service.auth.MenuService;

import java.util.List;

@Service(value = "MenuService")
public class MenuServiceImpl implements MenuService {

    @Autowired
    private MenuRepository menuRepository;

    @Override
    public List<Menu> findByBnNameContaining(String bnName) {
        return menuRepository.findByBnNameContaining(bnName);
    }

    @Override
    public List<Menu> findByIsActiveTrue() {
        return menuRepository.findByIsActiveTrue();
    }

//    @Override
//    public List<Menu> findByPIdIsNullAndIsActiveTrue() {
//        return menuRepository.findByPIdIsNullAndIsActiveTrue();
//    }
//
//    @Override
//    public List<Menu> findByPIdIsNotNullAndIsActiveTrue() {
//        return menuRepository.findByPIdIsNotNullAndIsActiveTrue();
//    }

    @Override
    public List<Menu> findByParentList(Long roleId) {
        return menuRepository.findByParentList(roleId);
    }
    @Override
    public List<Menu> findByChildList(Long roleId) {
        return menuRepository.findByChildList(roleId);
    }
    @Override
    public List<Menu> findByPidChildList(Long roleId,Long pId) {
        return menuRepository.findByPidChildList(roleId,pId);
    }
    
    @Override
    public List<Menu> findByParents(Long roleId) {
        return menuRepository.findByParents(roleId);
    }
    @Override
    public List<Menu> findByChilds(Long roleId) {
        return menuRepository.findByChilds(roleId);
    }

    @Override
    public List<Menu> findByIsActiveTrueAndPIdIsNullOrderByPriorityAsc() {
        return menuRepository.findByIsActiveTrueAndPIdIsNullOrderByPriorityAsc();
    }

    @Override
    public List<Menu> findByIsActiveTrueAndPIdIsNotNullOrderByPriorityAsc() {
        return menuRepository.findByIsActiveTrueAndPIdIsNotNullOrderByPriorityAsc();
    }

    @Override
    public Page<Menu> findByPIdIsNullOrderByPriorityAsc(Pageable pageable) {
        return menuRepository.findByPIdIsNullOrderByPriorityAsc(pageable);
    }

    @Override
    public List<Menu> findByPIdIsNotNullOrderByPriorityAsc() {
        return menuRepository.findByPIdIsNotNullOrderByPriorityAsc();
    }

    //region Default Method
    @Override
    public List<Menu> findAll() {
        return menuRepository.findAll();
    }

    @Override
    public Menu findById(Long id) {
        return menuRepository.findById(id).orElse(null);
    }

    @Override
    public Menu save(Menu menu) {
        return menuRepository.save(menu);
    }

    @Override
    public void delete(Long id) {
        menuRepository.deleteById(id);
    }
    //endregion

}
