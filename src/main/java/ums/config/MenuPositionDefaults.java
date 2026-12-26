package ums.config;

import ums.auth.model.Menu;
import ums.auth.repo.MenuRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Puts the two administration modules (Master Setup, Auth) under My Profile in the user menu the first time the
 * app starts with the menu_position column (added by ddl-auto=update). Only a top-level menu whose position was
 * never set is touched, so whatever is chosen later on the Menu screen ("Show In") is kept. The same update for
 * other databases: db/migration/menu-position.sql.
 */
@Component
public class MenuPositionDefaults implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(MenuPositionDefaults.class);
    private static final String[] PROFILE_MODULES = {"Master Setup", "Auth"};

    private final MenuRepository menuRepository;

    public MenuPositionDefaults(MenuRepository menuRepository) {
        this.menuRepository = menuRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String module : PROFILE_MODULES) {
            try {
                if (menuRepository.setPositionIfUnset(Menu.POSITION_PROFILE, module) > 0) {
                    LOG.info("Menu: '{}' is now shown under My Profile", module);
                }
            } catch (RuntimeException ex) {
                // never stop the app over a menu default; the position can still be set on the Menu screen
                LOG.warn("Menu: could not move '{}' under My Profile: {}", module, ex.getMessage());
            }
        }
    }
}
