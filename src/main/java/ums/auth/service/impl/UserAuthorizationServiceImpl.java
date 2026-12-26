package ums.auth.service.impl;

import ums.auth.model.Access;
import ums.auth.model.Menu;
import ums.auth.model.NavItem;
import ums.auth.model.Navigation;
import ums.auth.repo.AccessRepository;
import ums.auth.repo.MenuRepository;
import ums.auth.service.UserAuthorizationService;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Centralizes the full-access bypass so individual controllers never need their
 * own check: SUPERADMIN and ADMIN are always allowed (every module, every permission, every menu); every other role is
 * checked against the Access table (role x module x permission) configured
 * through the Access/Role admin screens.
 *
 * The permission key is the Menu row's url. A leading "/" is ignored on both sides, so a menu saved as
 * "/rank" and a check for 'rank' are the same permission.
 */
@Service("userAuthorizationService")
public class UserAuthorizationServiceImpl implements UserAuthorizationService {

    @Autowired
    private AccessRepository accessRepository;

    @Autowired
    private MenuRepository menuRepository;

    @Autowired
    private HttpSession session;

    @Override
    public boolean isAccess(String accessName, String permission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }

        if (isFullAccess(authentication)) {
            return true;
        }

        try {
            Long roleId = currentRoleId();
            if (roleId == null) {
                return false;
            }
            Access access = accessRepository.findByRoleIdAndUrlAndActionEnName(roleId, normalize(accessName), permission);
            return access != null && Boolean.TRUE.equals(access.getStatus());
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public List<NavItem> visibleMenus() {
        return new ArrayList<>(visibleTopLevel().values());
    }

    @Override
    public Navigation navigation() {
        Navigation navigation = new Navigation();
        visibleTopLevel().forEach((root, item) -> navigation.add(root.getMenuPosition(), item));
        return navigation;
    }

    /**
     * The current user's visible top-level entries with their Menu rows, in priority order. Empty when nobody is
     * signed in, nothing is granted, or the menu cannot be read (a broken menu must not break every page).
     */
    private Map<Menu, NavItem> visibleTopLevel() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Collections.emptyMap();
        }

        try {
            Set<Long> viewable = null; // null = no restriction (SUPERADMIN, ADMIN)
            if (!isFullAccess(authentication)) {
                Long roleId = currentRoleId();
                if (roleId == null) {
                    return Collections.emptyMap();
                }
                viewable = new HashSet<>(accessRepository.findViewFormIdsByRoleId(roleId));
                if (viewable.isEmpty()) {
                    return Collections.emptyMap();
                }
            }

            Map<Long, List<Menu>> byParent = new HashMap<>();
            List<Menu> roots = new ArrayList<>();
            for (Menu menu : menuRepository.findByIsActiveTrueOrderByPriorityAsc()) {
                if (menu.getPId() == null) {
                    roots.add(menu);
                } else {
                    byParent.computeIfAbsent(menu.getPId(), k -> new ArrayList<>()).add(menu);
                }
            }

            Map<Menu, NavItem> topLevel = new LinkedHashMap<>();
            for (Menu root : roots) {
                NavItem item = build(root, byParent, viewable);
                if (item != null) {
                    topLevel.put(root, item);
                }
            }
            return topLevel;
        } catch (Exception ex) {
            return Collections.emptyMap();
        }
    }

    private NavItem build(Menu node, Map<Long, List<Menu>> byParent, Set<Long> viewable) {
        if (Boolean.TRUE.equals(node.getIsHide())) {
            return null;
        }
        if (viewable != null && !viewable.contains(node.getId())) {
            return null;
        }

        List<Menu> children = byParent.getOrDefault(node.getId(), Collections.emptyList());
        if (children.isEmpty()) {
            String path = normalize(node.getUrl());
            if (path.isEmpty() || path.equals("#")) {
                return null;
            }
            return new NavItem(node.getId(), node.getEnName(), node.getBnName(), icon(node), "/" + path, node.getColorCode());
        }

        NavItem group = new NavItem(node.getId(), node.getEnName(), node.getBnName(), icon(node), null, node.getColorCode());
        for (Menu child : children) {
            NavItem item = build(child, byParent, viewable);
            if (item != null) {
                group.getChildren().add(item);
            }
        }
        return group.getChildren().isEmpty() ? null : group;
    }

    /** The Font Awesome class chosen for the menu, or null (NavItem then picks a line icon). */
    private String icon(Menu menu) {
        String icon = menu.getIcon();
        return (icon == null || icon.isBlank()) ? null : icon.trim();
    }

    private static String normalize(String url) {
        if (url == null) {
            return "";
        }
        String path = url.trim();
        while (path.startsWith("/")) {
            path = path.substring(1);
        }
        return path;
    }

    /** SUPERADMIN and ADMIN have every permission. */
    private boolean isFullAccess(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> "ROLE_SUPERADMIN".equals(authority) || "ROLE_ADMIN".equals(authority));
    }

    private Long currentRoleId() {
        Object roleIdAttribute = session.getAttribute("roleId");
        return roleIdAttribute == null ? null : Long.valueOf(roleIdAttribute.toString());
    }

}
