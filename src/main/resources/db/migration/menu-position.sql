-- Where each top-level menu is shown ("Show In" on the Menu screen):
--   SIDE    = left sidebar, as a module card (also what an unset value means)
--   TOP     = top bar
--   PROFILE = user menu at the top right, under My Profile
-- Sub-modules and menus are always shown with their top-level menu.
--
-- Additive + idempotent. ddl-auto=update adds the column on the next boot, and the app itself
-- (ums.config.MenuPositionDefaults) then moves Master Setup and Auth under My Profile while their position is
-- still unset. This script does the same for databases where ddl-auto is not "update".

-- ---------------------------------------------------------------- COLUMN
SET @has_column = (SELECT COUNT(*) FROM information_schema.columns
                   WHERE table_schema = DATABASE() AND table_name = 'menu' AND column_name = 'menu_position');
SET @ddl = IF(@has_column = 0, 'ALTER TABLE menu ADD COLUMN menu_position VARCHAR(10) NULL', 'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------- DEFAULTS (only rows never set)
UPDATE menu SET menu_position = 'PROFILE'
WHERE p_id IS NULL AND menu_position IS NULL AND en_name IN ('Master Setup', 'Auth');
