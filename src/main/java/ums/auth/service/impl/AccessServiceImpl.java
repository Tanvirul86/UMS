package ums.auth.service.impl;

import ums.auth.model.Access;
import ums.auth.repo.AccessRepository;
import ums.auth.service.AccessService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service(value = "AccessService")
public class AccessServiceImpl implements AccessService {

    @Autowired
    private AccessRepository accessRepository;

    @Override
    public List<Access> findByRoleIdOrderByFormIdAscActionIdAsc(Long roleId) {
        return accessRepository.findByRoleIdOrderByFormIdAscActionIdAsc(roleId);
    }

    @Override
    public Access findByRoleIdAndUrlAndActionEnName(Long roleId,String url, String actionEnName) {
        return accessRepository.findByRoleIdAndUrlAndActionEnName(roleId,url,actionEnName);
    }

    @Override
    public List<Access> findByStatusTrueGroupByFormId() {
        return accessRepository.findByStatusTrueGroupByFormId();
    }

    @Override
    public List<Access> findByParentList(Long roleId) {
        return accessRepository.findByParentList(roleId);
    }

    @Override
    public List<Access> findByChildList(Long roleId) {
        return accessRepository.findByChildList(roleId);
    }

    @Override
    public List<Access> findByRoleIdAndStatusTrueOrderByFormIdAsc(Long roleId) {
        return accessRepository.findByRoleIdAndStatusTrueOrderByFormIdAsc(roleId);
    }

    @Override
    public List<Access> findByRoleIdAndFormIdAndActionId(Long roleId, Long formId, Long actionId) {
        return accessRepository.findByRoleIdAndFormIdAndActionId(roleId, formId, actionId);
    }

    //region Default Method
    @Override
    public List<Access> findAll() {
        return accessRepository.findAll();
    }

    @Override
    public Access findById(Long id) {
        return accessRepository.findById(id).orElse(null);
    }

    @Override
    public Access save(Access access) {
        return accessRepository.save(access);
    }

    @Override
    public void delete(Long id) {
        accessRepository.deleteById(id);
    }
    //endregion

}
