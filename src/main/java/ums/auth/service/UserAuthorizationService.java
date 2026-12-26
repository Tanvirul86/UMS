package ums.auth.service;

import ums.auth.model.NavItem;
import ums.auth.model.Navigation;


import java.util.List;

public interface UserAuthorizationService {

    /**
     * SUPERADMIN and ADMIN are always granted, regardless of Access-table data.
     * Every other role is checked against the assigned Access/Permission rows
     * for their role, the given module (accessName), and the given permission
     * (VIEW/ADD/EDIT/DELETE).
     *
     * Used both by @PreAuthorize (backend) and by Thymeleaf (button visibility),
     * so what the UI shows and what the server allows always have the same meaning.
     */
    boolean isAccess(String accessName, String permission);

    /**
     * The sidebar tree the current user may see. An entry is included when it is active, not hidden and
     * VIEW is granted on it (and on every ancestor); a group is only included if at least one of its children
     * is, and a leaf needs a real url. SUPERADMIN and ADMIN see every active, non-hidden entry. Group vs leaf is decided
     * by the tree structure (has children), not by menu_type.
     */
    List<NavItem> visibleMenus();

    /**
     * The same tree as visibleMenus(), split by where each top-level menu is shown (Menu "Show In"): sidebar,
     * top bar or the user menu under My Profile. One call per page (fragments/menu.html).
     */
    Navigation navigation();

}
