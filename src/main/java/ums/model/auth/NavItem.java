package ums.model.auth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** One menu entry the current user is allowed to see (built by UserAuthorizationService.navigation()). */
public class NavItem {

    /** Number of module colours in ums-shell.css (.ums-tone-0 ... .ums-tone-7), used when a menu has no colour code. */
    private static final int TONES = 8;
    private static final Pattern HEX_COLOUR = Pattern.compile("#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})");

    private final Long id;
    private final String enName;
    private final String bnName;
    private final String icon;
    private final String link;
    private final String colorCode;
    private final List<NavItem> children = new ArrayList<>();

    /**
     * @param icon      Font Awesome class from the Menu row, or null
     * @param link      context-relative path such as "/rank", or null for a group
     * @param colorCode colour code from the Menu row (only a #rgb / #rrggbb value is used), or null
     */
    public NavItem(Long id, String enName, String bnName, String icon, String link, String colorCode) {
        this.id = id;
        this.enName = enName;
        this.bnName = bnName;
        this.icon = icon;
        this.link = link;
        this.colorCode = colorCode;
    }

    public Long getId() {
        return id;
    }

    public String getEnName() {
        return enName;
    }

    public String getBnName() {
        return bnName;
    }

    /** Font Awesome class chosen on the Menu screen; null when none was chosen. */
    public String getIcon() {
        return icon;
    }

    /** Context-relative path such as "/rank" (no context path, no host); null for a group. */
    public String getLink() {
        return link;
    }

    public List<NavItem> getChildren() {
        return children;
    }

    public boolean isGroup() {
        return !children.isEmpty();
    }

    /** Number of pages reachable through this entry (1 for a link, the links of all its sub-menus for a group). */
    public int getLinkCount() {
        if (children.isEmpty()) {
            return link == null ? 0 : 1;
        }
        int count = 0;
        for (NavItem child : children) {
            count += child.getLinkCount();
        }
        return count;
    }

    /** The menu's own colour (#rgb or #rrggbb) for its module tile; null when it has none or it is not a colour. */
    public String getTone() {
        if (colorCode == null) {
            return null;
        }
        String colour = colorCode.trim();
        return HEX_COLOUR.matcher(colour).matches() ? colour : null;
    }

    /** Stable index of the default module colour (.ums-tone-N), used when the menu has no colour of its own. */
    public int getToneIndex() {
        return id == null ? 0 : (int) Math.floorMod(id, (long) TONES);
    }

    /**
     * Id of the matching line icon in static/images/ums-icons.svg, chosen from the menu name first and the
     * Font Awesome class second. A menu without an icon gets the generic module icon ("i-layers"); null when a
     * Font Awesome icon was chosen that has no line-icon match, so the page shows that Font Awesome icon instead.
     */
    public String getSvgIcon() {
        String name = enName == null ? "" : enName.toLowerCase(Locale.ROOT);
        String fa = icon == null ? "" : icon.toLowerCase(Locale.ROOT);
        if (name.contains("dashboard") || name.equals("home")) return "i-home";
        if (name.contains("setup") || name.contains("setting") || name.contains("config")) return "i-gear";
        if (name.contains("auth") || name.contains("role") || name.contains("access") || name.contains("permission")) return "i-shield";
        if (name.contains("report") || name.contains("analytic")) return "i-chart";
        if (name.contains("event")) return "i-bell";
        if (name.contains("order")) return "i-file";
        if (name.contains("history")) return "i-folder";
        if (name.contains("to&e") || name.contains("toe")) return "i-sitemap";
        if (name.contains("eqpt") || name.contains("equipment")) return "i-box";
        if (name.contains("officer")) return "i-users";
        if (name.contains("parade")) return "i-user-check";
        if (name.contains("outpass") || name.contains("out pass")) return "i-clipboard-check";
        if (name.contains("vehicle") || name.contains("transport")) return "i-truck";
        if (name.contains("task")) return "i-clipboard";
        if (name.contains("leave") || name.contains("attendance") || name.contains("calendar") || name.contains("training")) return "i-calendar";
        if (name.contains("inventory") || name.contains("logistic") || name.contains("store")) return "i-box";
        if (name.contains("map") || name.contains("location")) return "i-map";
        if (name.contains("personnel") || name.contains("user") || name.contains("profile")) return "i-users";
        if (name.contains("unit") || name.contains("organization") || name.contains("organisation")) return "i-sitemap";
        if (name.contains("operation")) return "i-target";
        if (name.contains("admin") || name.contains("document")) return "i-file";
        if (fa.contains("shield")) return "i-shield";
        if (fa.contains("user-plus")) return "i-user-plus";
        if (fa.contains("map") || fa.contains("location")) return "i-map";
        if (fa.contains("users") || fa.contains("user-friends")) return "i-users";
        if (fa.contains("user")) return "i-user";
        if (fa.contains("sitemap") || fa.contains("project-diagram")) return "i-sitemap";
        if (fa.contains("calendar")) return "i-calendar";
        if (fa.contains("box") || fa.contains("cube") || fa.contains("dropbox")) return "i-box";
        if (fa.contains("file") || fa.contains("copy")) return "i-file";
        if (fa.contains("chart") || fa.contains("poll")) return "i-chart";
        if (fa.contains("cog") || fa.contains("tools") || fa.contains("wrench") || fa.contains("sliders")) return "i-gear";
        if (fa.contains("folder")) return "i-folder";
        if (fa.contains("home") || fa.contains("tachometer")) return "i-home";
        if (fa.contains("bullseye") || fa.contains("crosshairs")) return "i-target";
        if (fa.contains("briefcase")) return "i-briefcase";
        if (fa.isBlank() || fa.contains("layer")) return "i-layers";
        return null;
    }
}
