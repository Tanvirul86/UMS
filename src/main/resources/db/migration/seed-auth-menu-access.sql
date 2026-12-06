-- Permission-driven UI: additive seed for ACTION / MENU.
--
-- The sidebar is built from the MENU tree filtered by ACCESS (VIEW) for the user's role, and every
-- @PreAuthorize / Thymeleaf check is isAccess('<menu.url>', '<ACTION>'). This makes sure the app's real
-- modules exist as MENU rows (otherwise e.g. the Role / Access / Action / Menu screens would not be
-- reachable from the sidebar) and that the four actions exist.
--
-- Additive + idempotent: nothing that already exists is changed, and re-running it inserts nothing new.
-- Existing rows are matched ignoring a leading "/" on the url and ignoring case on action names, so it
-- coexists with rows created on the Menu / Action screens. No ACCESS rows are seeded: grant them on the
-- Access screen (SUPERADMIN bypasses ACCESS and sees every active menu).
--
-- Conventions (same as the rows already created through the screens):
--   * MENU.url is BOTH the sidebar link and the permission key used by the controllers ('/rank' == 'rank').
--   * A module/group is shown only if the role can VIEW it AND at least one child; group vs leaf is decided by
--     whether the row has children, not by menu_type.

-- ---------------------------------------------------------------- ACTIONS
INSERT INTO `action` (en_name, bn_name, is_active)
SELECT 'View', 'দেখুন', 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `action` WHERE UPPER(en_name) = 'VIEW');
INSERT INTO `action` (en_name, bn_name, is_active)
SELECT 'Add', 'যোগ করুন', 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `action` WHERE UPPER(en_name) = 'ADD');
INSERT INTO `action` (en_name, bn_name, is_active)
SELECT 'Edit', 'সম্পাদনা', 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `action` WHERE UPPER(en_name) = 'EDIT');
INSERT INTO `action` (en_name, bn_name, is_active)
SELECT 'Delete', 'মুছুন', 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `action` WHERE UPPER(en_name) = 'DELETE');

-- ---------------------------------------------------------------- MODULES (level 0)
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, is_dim, is_hide, is_active)
SELECT NULL, 'Master Setup', 'মাস্টার সেটআপ', 1, '', 'fas fa-copy', 'module', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE p_id IS NULL AND en_name = 'Master Setup');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, is_dim, is_hide, is_active)
SELECT NULL, 'Auth', 'অনুমোদন ব্যবস্থাপনা', 2, '', 'fas fa-user-shield', 'module', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE p_id IS NULL AND en_name = 'Auth');

SET @master = (SELECT id FROM menu WHERE p_id IS NULL AND en_name = 'Master Setup' ORDER BY id LIMIT 1);
SET @auth   = (SELECT id FROM menu WHERE p_id IS NULL AND en_name = 'Auth' ORDER BY id LIMIT 1);

-- ---------------------------------------------------------------- MENUS (level 1)
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, is_dim, is_hide, is_active)
SELECT @master, 'Rank', 'পদমর্যাদা', 1, '/rank', 'fas fa-chevron-right', 'menu', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'rank');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, is_dim, is_hide, is_active)
SELECT @master, 'Unit', 'ইউনিট', 2, '/unit', 'fas fa-chevron-right', 'menu', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'unit');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, is_dim, is_hide, is_active)
SELECT @master, 'User', 'ব্যবহারকারী', 3, '/profile', 'fas fa-chevron-right', 'menu', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'profile');

INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, is_dim, is_hide, is_active)
SELECT @auth, 'Role', 'ভূমিকা', 1, '/role', 'fas fa-chevron-right', 'menu', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'role');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, is_dim, is_hide, is_active)
SELECT @auth, 'Access', 'অ্যাক্সেস', 2, '/access', 'fas fa-chevron-right', 'menu', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'access');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, is_dim, is_hide, is_active)
SELECT @auth, 'Action', 'অ্যাকশন', 3, '/action', 'fas fa-chevron-right', 'menu', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'action');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, is_dim, is_hide, is_active)
SELECT @auth, 'Menu', 'মেনু', 4, '/menu', 'fas fa-chevron-right', 'menu', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'menu');

-- ---------------------------------------------------------------- OPTIONAL: ACCESS for ADMIN (not applied automatically)
-- The old hard-coded sidebar showed ADMIN the User screen.
-- To restore exactly that (all four actions + the Master Setup group), run the statements below, or tick the
-- same boxes for the ADMIN role on the Access screen.
--
-- INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
-- SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
-- FROM auth_role r
-- JOIN menu m ON TRIM(LEADING '/' FROM TRIM(m.url)) IN ('profile')
--             OR m.id = @master
-- JOIN `action` a ON UPPER(a.en_name) IN ('VIEW', 'ADD', 'EDIT', 'DELETE') AND (m.id <> @master OR UPPER(a.en_name) = 'VIEW')
-- WHERE r.AUTHORITY = 'ADMIN'
--   AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);
