package ums.model.auth;

import jakarta.persistence.*;

import java.util.Locale;

@Entity
@Table(name = "menu")
public class Menu {

    /*
     * "Show In" (Menu screen): where a top-level menu is shown. Its sub-modules and menus are shown with it.
     * An unset value means the sidebar.
     */
    /** Left sidebar, as a module card (the default). */
    public static final String POSITION_SIDE = "SIDE";
    /** Top bar. */
    public static final String POSITION_TOP = "TOP";
    /** User menu at the top right, under My Profile. */
    public static final String POSITION_PROFILE = "PROFILE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", unique = true)
    private Long id;

    @Column(name = "p_id")
    private Long PId;

    @Column(name = "en_name")
    private String enName;

    @Column(name = "bn_name")
    private String bnName;

    @Column(name = "priority")
    private Integer priority;

    @Column(name = "url", nullable = false)
    private String url;

    @Column(name = "icon")
    private String icon;
    
    @Column(name = "menu_type")
    private String menuType; // module, submodule, menu

    @Column(name = "color_code")
    private String colorCode;

    /** One of the POSITION_ values; only read for a top-level menu (see positionOf). */
    @Column(name = "menu_position", length = 10)
    private String menuPosition;

    @Column(name = "is_dim")
    private Boolean isDim;

    @Column(name = "is_hide")
    private Boolean isHide;

    @Column(name = "is_active")
    private Boolean isActive = true;

////////////////////////////////////////////////////////////////////////////
    @Transient
    private int count; 

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getPId() {
        return PId;
    }

    public void setPId(Long PId) {
        this.PId = PId;
    }

    public String getEnName() {
        return enName;
    }

    public void setEnName(String enName) {
        this.enName = enName.trim();
    }

    public String getBnName() {
        return bnName;
    }

    public void setBnName(String bnName) {
        this.bnName = bnName.trim();
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url.trim();
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getMenuType() {
        return menuType;
    }

    public void setMenuType(String menuType) {
        this.menuType = menuType;
    }

    public Boolean getIsDim() {
        return isDim;
    }

    public void setIsDim(Boolean isDim) {
        this.isDim = isDim;
    }

    public Boolean getIsHide() {
        return isHide;
    }

    public void setIsHide(Boolean hide) {
        isHide = hide;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

	public int getCount() {
		return count;
	}

	public void setCount(int count) {
		this.count = count;
	}

	public String getColorCode() {
		return colorCode;
	}

	public void setColorCode(String colorCode) {
		this.colorCode = colorCode;
	}

    public String getMenuPosition() {
        return menuPosition;
    }

    /** Stores SIDE, TOP or PROFILE (case and spaces ignored); blank clears it, anything else is SIDE. */
    public void setMenuPosition(String menuPosition) {
        this.menuPosition = (menuPosition == null || menuPosition.isBlank()) ? null : positionOf(menuPosition);
    }

    /** Where this menu is shown when it is a top-level menu: SIDE, TOP or PROFILE (an unset position is SIDE). */
    public String getShownIn() {
        return positionOf(menuPosition);
    }

    /** The area a stored position stands for: TOP or PROFILE when set to one of them, otherwise SIDE. */
    public static String positionOf(String value) {
        String position = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        return POSITION_TOP.equals(position) || POSITION_PROFILE.equals(position) ? position : POSITION_SIDE;
    }
}