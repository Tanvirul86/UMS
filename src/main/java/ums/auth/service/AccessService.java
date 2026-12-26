package ums.auth.service;

import ums.auth.model.Access;


import java.util.List;

public interface AccessService {

    List<Access> findByRoleIdOrderByFormIdAscActionIdAsc(Long roleId);

    Access findByRoleIdAndUrlAndActionEnName(Long roleId,String url, String actionEnName);

    List<Access> findByStatusTrueGroupByFormId();

    List<Access> findByParentList(Long roleId);

    List<Access> findByChildList(Long roleId);

    List<Access> findByRoleIdAndStatusTrueOrderByFormIdAsc(Long roleId);

    List<Access> findByRoleIdAndFormIdAndActionId(Long roleId, Long formId, Long actionId);

    //region Default Method
    List<Access> findAll();

    Access findById(Long id);

    Access save(Access access);

    void delete(Long id);
    //endregion
}
