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

-- Outpass Management: USER can open it and request (VIEW, ADD); ADMIN can also approve (ADD, EDIT).
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'outpass'
JOIN `action` a ON (r.AUTHORITY = 'USER'  AND UPPER(a.en_name) IN ('VIEW', 'ADD'))
                OR (r.AUTHORITY = 'ADMIN' AND UPPER(a.en_name) IN ('ADD', 'EDIT'))
WHERE r.AUTHORITY IN ('USER', 'ADMIN')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- ADJT (Adjutant): approves out-passes (outpass VIEW, ADD, EDIT) and opens the other unit modules (VIEW).
-- Give a user this role from the user form ("Role"). ADMIN keeps its approval rights too.
INSERT INTO auth_role (AUTHORITY, BN_AUTHORITY, IS_ACTIVE)
SELECT 'ADJT', NULL, 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM auth_role WHERE AUTHORITY = 'ADJT');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) IN ('parade-state', 'leave', 'outpass', 'vehicle', 'task')
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (TRIM(LEADING '/' FROM TRIM(m.url)) = 'outpass' AND UPPER(a.en_name) IN ('ADD', 'EDIT'))
WHERE r.AUTHORITY = 'ADJT'
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Event Update: the day's events (pasted message), also shown on the dashboard.
-- ADMIN and ADJT post it (VIEW, EDIT); USER reads it (VIEW).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Event Update', 'ইভেন্ট আপডেট', 0, '/event-update', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'event-update');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'event-update'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (r.AUTHORITY IN ('ADMIN', 'ADJT') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Daily Orders Part-1: the CO's orders for the day, also shown on the dashboard.
-- ADMIN and ADJT post them (VIEW, EDIT); USER reads them (VIEW).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Daily Orders', 'দৈনিক আদেশ', 0, '/daily-orders', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'daily-orders');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'daily-orders'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (r.AUTHORITY IN ('ADMIN', 'ADJT') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Top bar: the old test entry "Me" (linked to /rank) becomes Unit History; everyone can open it (VIEW).
UPDATE menu SET en_name = 'Unit History', bn_name = 'ইউনিট ইতিহাস', url = '/unit-history', menu_type = 'module',
                menu_position = 'TOP', priority = 1, is_active = 1, is_hide = 0
WHERE p_id IS NULL AND en_name = 'Me' AND TRIM(LEADING '/' FROM TRIM(url)) = 'rank'
  AND NOT EXISTS (SELECT 1 FROM (SELECT url FROM menu) u WHERE TRIM(LEADING '/' FROM TRIM(u.url)) = 'unit-history');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Unit History', 'ইউনিট ইতিহাস', 1, '/unit-history', '', 'module', 'TOP', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'unit-history');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'unit-history'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);
