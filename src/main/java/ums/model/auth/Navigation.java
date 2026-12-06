package ums.model.auth;

import java.util.ArrayList;
import java.util.List;

/**
 * The menus the current user may see, split by where each top-level menu is shown ("Show In" on the Menu
 * screen): the sidebar, the top bar, or the user menu under My Profile. Built by
 * UserAuthorizationService.navigation() and read by fragments/menu.html.
 */
public class Navigation {

    private final List<NavItem> side = new ArrayList<>();
    private final List<NavItem> top = new ArrayList<>();
    private final List<NavItem> profile = new ArrayList<>();

    /** Adds a top-level entry to the area its Menu position names (see Menu.positionOf). */
    public void add(String position, NavItem item) {
        switch (Menu.positionOf(position)) {
            case Menu.POSITION_TOP -> top.add(item);
            case Menu.POSITION_PROFILE -> profile.add(item);
            default -> side.add(item);
        }
    }

    /** Modules shown as cards in the left sidebar. */
    public List<NavItem> getSide() {
        return side;
    }

    /** Modules shown in the top bar. */
    public List<NavItem> getTop() {
        return top;
    }

    /** Modules shown in the user menu (top right), under My Profile. */
    public List<NavItem> getProfile() {
        return profile;
    }
}
