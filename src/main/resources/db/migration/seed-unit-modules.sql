-- Unit modules in the sidebar: Parade State, Leave, Outpass, Vehicle and Task Management.
-- Each is a top-level Menu row shown in the side menu ("Show In: Side Menu"); its url is the page link and the
-- permission key used by ModuleController. Additive + idempotent: re-running it changes nothing.

-- The old, empty "Leave Mngt System" entry becomes Leave Management.
UPDATE menu
SET en_name = 'Leave Management', bn_name = 'ছুটি ব্যবস্থাপনা', url = '/leave', menu_type = 'module',
    menu_position = 'SIDE', priority = 2, is_active = 1, is_hide = 0, is_dim = 0
WHERE p_id IS NULL AND en_name = 'Leave Mngt System'
  AND NOT EXISTS (SELECT 1 FROM (SELECT url FROM menu) m WHERE TRIM(LEADING '/' FROM TRIM(m.url)) = 'leave');

INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Parade State', 'প্যারেড স্টেট', 1, '/parade-state', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'parade-state');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Leave Management', 'ছুটি ব্যবস্থাপনা', 2, '/leave', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'leave');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Outpass Management', 'আউটপাস ব্যবস্থাপনা', 3, '/outpass', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'outpass');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Vehicle Management', 'যানবাহন ব্যবস্থাপনা', 4, '/vehicle', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'vehicle');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Task Management', 'কাজ ব্যবস্থাপনা', 5, '/task', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'task');

-- ADMIN can open all five (VIEW). SUPERADMIN needs no rows. Other roles: tick VIEW on the Access screen.
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) IN ('parade-state', 'leave', 'outpass', 'vehicle', 'task')
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY = 'ADMIN'
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);
