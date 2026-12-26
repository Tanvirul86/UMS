-- Unit modules in the sidebar: Parade State, Leave, Outpass and Task Management (Vehicle was removed, see the end).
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
SELECT NULL, 'Task Management', 'কাজ ব্যবস্থাপনা', 5, '/task', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'task');

-- ADMIN can open all four (VIEW). SUPERADMIN needs no rows. Other roles: tick VIEW on the Access screen.
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) IN ('parade-state', 'leave', 'outpass', 'task')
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
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) IN ('parade-state', 'leave', 'outpass', 'task')
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (TRIM(LEADING '/' FROM TRIM(m.url)) = 'outpass' AND UPPER(a.en_name) IN ('ADD', 'EDIT'))
WHERE r.AUTHORITY = 'ADJT'
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Event Update: the day's events (pasted message), also shown on the dashboard.
-- ADMIN and ADJT post it (VIEW, EDIT); USER reads it (VIEW).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Event Update', 'ইভেন্ট আপডেট', 2, '/event-update', '', 'module', 'TOP', 0, 0, 1 FROM DUAL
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
SELECT NULL, 'Daily Orders', 'দৈনিক আদেশ', 3, '/daily-orders', '', 'module', 'TOP', 0, 0, 1 FROM DUAL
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

-- Event Update and Daily Orders sit in the top bar (after Unit History), not the sidebar.
UPDATE menu SET menu_position = 'TOP', priority = 2 WHERE p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(url)) = 'event-update';
UPDATE menu SET menu_position = 'TOP', priority = 3 WHERE p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(url)) = 'daily-orders';

-- Unit History: ADMIN and ADJT can edit the text (EDIT); everyone already reads it (VIEW).
-- The history text itself is kept only in the database (it is not part of this repository).
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'unit-history'
JOIN `action` a ON UPPER(a.en_name) = 'EDIT'
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- TO&E (top bar): opens the TO&E PDF. Everyone reads it (VIEW); ADMIN and ADJT upload a new one (EDIT).
-- The PDF itself is kept in the database (unit_document), not in this repository.
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'TO&E', NULL, 4, '/toe', '', 'module', 'TOP', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'toe');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'toe'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (r.AUTHORITY IN ('ADMIN', 'ADJT') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Sig Eqpt (top bar, after TO&E): the unit's signal equipment. Everyone reads it (VIEW).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Sig Eqpt', 'সিগন্যাল সরঞ্জাম', 5, '/sig-eqpt', '', 'module', 'TOP', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'sig-eqpt');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'sig-eqpt'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Officers List (top bar, after Sig Eqpt). Everyone reads it (VIEW).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Officers List', 'অফিসারদের তালিকা', 6, '/officers', '', 'module', 'TOP', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'officers');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'officers'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Officers List opens the officers' nominal roll PDF (kept in the database, unit_document code "officers").
-- ADMIN and ADJT upload a new roll (EDIT); everyone already reads it (VIEW).
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'officers'
JOIN `action` a ON UPPER(a.en_name) = 'EDIT'
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Sig Eqpt opens the state of signal equipment PDF (kept in the database, unit_document code "sig-eqpt").
-- ADMIN and ADJT upload a new state (EDIT); everyone already reads it (VIEW).
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'sig-eqpt'
JOIN `action` a ON UPPER(a.en_name) = 'EDIT'
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Unit Duty: day-wise duty personnel shown on the dashboard. A hidden menu row (is_hide = 1) only carries the
-- permission; the page is reached from the dashboard card. ADMIN and ADJT set it (VIEW, EDIT); USER reads it (VIEW).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Unit Duty', 'ইউনিট ডিউটি', 9, '/unit-duty', '', 'module', 'SIDE', 0, 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'unit-duty');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'unit-duty'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (r.AUTHORITY IN ('ADMIN', 'ADJT') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Unit Strength: the dashboard card's numbers, edited on /unit-strength/edit. A hidden menu row (is_hide = 1)
-- carries the permission: ADMIN edits it (SUPERADMIN always can).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Unit Strength', 'ইউনিট শক্তি', 9, '/unit-strength', '', 'module', 'SIDE', 0, 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'unit-strength');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'unit-strength'
JOIN `action` a ON UPPER(a.en_name) IN ('VIEW', 'EDIT')
WHERE r.AUTHORITY = 'ADMIN'
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Upcoming Imp Events (dashboard card). A hidden menu row (is_hide = 1) carries the permission; the page is
-- reached from the card. ADMIN and ADJT add / change events (VIEW, EDIT); USER reads them (VIEW).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Upcoming Imp Events', 'আসন্ন গুরুত্বপূর্ণ ইভেন্ট', 9, '/imp-events', '', 'module', 'SIDE', 0, 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'imp-events');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'imp-events'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (r.AUTHORITY IN ('ADMIN', 'ADJT') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- BSM and Coy Comd: approve out-passes and leave together with the Adjt. They read the same modules as the Adjt
-- (VIEW) but do not edit the unit pages (Event Update, Daily Orders, ...).
INSERT INTO auth_role (AUTHORITY, BN_AUTHORITY, IS_ACTIVE)
SELECT 'BSM', NULL, 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM auth_role WHERE AUTHORITY = 'BSM');
INSERT INTO auth_role (AUTHORITY, BN_AUTHORITY, IS_ACTIVE)
SELECT 'COY_COMD', NULL, 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM auth_role WHERE AUTHORITY = 'COY_COMD');

-- every VIEW the Adjt has
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, x.form_id, x.action_id, x.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN access x ON x.role_id = (SELECT ID FROM auth_role WHERE AUTHORITY = 'ADJT')
JOIN `action` a ON a.id = x.action_id AND UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY IN ('BSM', 'COY_COMD')
  AND NOT EXISTS (SELECT 1 FROM access y WHERE y.role_id = r.ID AND y.form_id = x.form_id AND y.action_id = x.action_id);

-- Out-pass and leave: approvers (ADMIN, ADJT, BSM, COY_COMD) apply and approve (VIEW, ADD, EDIT); USER applies (VIEW, ADD)
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) IN ('outpass', 'leave')
JOIN `action` a ON UPPER(a.en_name) IN ('VIEW', 'ADD')
                OR (r.AUTHORITY IN ('ADMIN', 'ADJT', 'BSM', 'COY_COMD') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'BSM', 'COY_COMD', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access y WHERE y.role_id = r.ID AND y.form_id = m.id AND y.action_id = a.id);

-- ---------------------------------------------------------------- approvers, round 2
-- Out-pass approvers: ADJT, BSM, CSM, COY_COMD (+ ADMIN). Leave approvers: CSM, COY_COMD, ADJT (+ ADMIN).
-- The BSM only sees leave (hidden menu "leave-monitor", VIEW), he does not approve it.
INSERT INTO auth_role (AUTHORITY, BN_AUTHORITY, IS_ACTIVE)
SELECT 'CSM', NULL, 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM auth_role WHERE AUTHORITY = 'CSM');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, x.form_id, x.action_id, x.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN access x ON x.role_id = (SELECT ID FROM auth_role WHERE AUTHORITY = 'ADJT')
JOIN `action` a ON a.id = x.action_id AND UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY = 'CSM'
  AND NOT EXISTS (SELECT 1 FROM access y WHERE y.role_id = r.ID AND y.form_id = x.form_id AND y.action_id = x.action_id);

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) IN ('outpass', 'leave')
JOIN `action` a ON UPPER(a.en_name) IN ('VIEW', 'ADD', 'EDIT')
WHERE r.AUTHORITY = 'CSM'
  AND NOT EXISTS (SELECT 1 FROM access y WHERE y.role_id = r.ID AND y.form_id = m.id AND y.action_id = a.id);

DELETE x FROM access x
JOIN auth_role r ON r.ID = x.role_id AND r.AUTHORITY = 'BSM'
JOIN menu m ON m.id = x.form_id AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'leave'
JOIN `action` a ON a.id = x.action_id AND UPPER(a.en_name) = 'EDIT';

INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Leave Monitor', 'ছুটি পর্যবেক্ষণ', 9, '/leave-monitor', '', 'module', 'SIDE', 0, 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'leave-monitor');
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'leave-monitor'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY = 'BSM'
  AND NOT EXISTS (SELECT 1 FROM access y WHERE y.role_id = r.ID AND y.form_id = m.id AND y.action_id = a.id);

-- ---------------------------------------------------------------- Parade State, Task
-- Parade State: seen by ADMIN, ADJT, BSM, CSM, COY_COMD; reported (EDIT) by ADMIN, ADJT, BSM, CSM.
-- Task: everyone sees own tasks (VIEW); ADMIN, ADJT, BSM, CSM, COY_COMD give tasks (ADD); ADMIN, ADJT see all (EDIT).
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) IN ('parade-state', 'task')
JOIN `action` a ON
     (TRIM(LEADING '/' FROM TRIM(m.url)) = 'parade-state' AND r.AUTHORITY IN ('ADMIN','ADJT','BSM','CSM','COY_COMD') AND UPPER(a.en_name) = 'VIEW')
  OR (TRIM(LEADING '/' FROM TRIM(m.url)) = 'parade-state' AND r.AUTHORITY IN ('ADMIN','ADJT','BSM','CSM') AND UPPER(a.en_name) = 'EDIT')
  OR (TRIM(LEADING '/' FROM TRIM(m.url)) = 'task' AND UPPER(a.en_name) = 'VIEW')
  OR (TRIM(LEADING '/' FROM TRIM(m.url)) = 'task' AND r.AUTHORITY IN ('ADMIN','ADJT','BSM','CSM','COY_COMD') AND UPPER(a.en_name) = 'ADD')
  OR (TRIM(LEADING '/' FROM TRIM(m.url)) = 'task' AND r.AUTHORITY IN ('ADMIN','ADJT') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'BSM', 'CSM', 'COY_COMD', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access y WHERE y.role_id = r.ID AND y.form_id = m.id AND y.action_id = a.id);

-- Officer ranks shown as the unit writes them ("Lt Col Rahman").
UPDATE `rank` SET short_name = 'Lt Col' WHERE en_name = 'Lieutenant Colonel' AND (short_name IS NULL OR short_name = '');
UPDATE `rank` SET short_name = 'Maj' WHERE en_name = 'Major' AND (short_name IS NULL OR short_name = '');
UPDATE `rank` SET short_name = 'Capt' WHERE en_name = 'Captain' AND (short_name IS NULL OR short_name = '');
UPDATE `rank` SET short_name = 'Lt' WHERE en_name = 'Lieutenant' AND (short_name IS NULL OR short_name = '');

-- Parade State (daily morning parade state): everyone reads it (USER VIEW too); ADMIN, ADJT, BSM, CSM update it.
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'parade-state'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY = 'USER'
  AND NOT EXISTS (SELECT 1 FROM access y WHERE y.role_id = r.ID AND y.form_id = m.id AND y.action_id = a.id);

-- Photo Gallery (sidebar): everyone sees the photos and the dashboard slideshow (VIEW); ADMIN and ADJT upload,
-- caption, order and delete them (EDIT). The photos themselves are kept only in the database.
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Photo Gallery', 'ফটো গ্যালারি', 6, '/gallery', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'gallery');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'gallery'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (r.AUTHORITY IN ('ADMIN', 'ADJT') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'BSM', 'CSM', 'COY_COMD', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Manpower State (top bar): every member coy-wise with filters. Everyone reads it (VIEW); ADMIN and ADJT set a
-- member's coy and trade (EDIT). Coy / trade are kept in member_info (filled from the unit's own list, not this repo).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Manpower State', 'জনবল', 7, '/manpower', '', 'module', 'TOP', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'manpower');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'manpower'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (r.AUTHORITY IN ('ADMIN', 'ADJT') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'BSM', 'CSM', 'COY_COMD', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- Officers List is kept as data (officer_entry, officer_roll_meta) instead of a PDF; same menu and permissions
-- (everyone VIEW, ADMIN and ADJT EDIT). The officers' details live only in the database.

-- Duty Allotment (sidebar): duties allotted from the Manpower State (automatically, every day), each member's duty
-- in the last 30 days, and the duty requirements; it fills the parade state. Everyone reads it (VIEW);
-- ADMIN, ADJT, BSM and CSM allot and set the requirements (EDIT).
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Duty Allotment', 'ডিউটি বণ্টন', 2, '/duty-allot', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'duty-allot');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'duty-allot'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
                OR (r.AUTHORITY IN ('ADMIN', 'ADJT', 'BSM', 'CSM') AND UPPER(a.en_name) = 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT', 'BSM', 'CSM', 'COY_COMD', 'USER')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- ---------------------------------------------------------------- Vehicle Management removed
-- The module is gone from the code: its menu is hidden and its access rows removed. Tables vehicle and vehicle_trip
-- are left as they are (empty).
UPDATE menu SET is_active = 0, is_hide = 1
WHERE p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(url)) = 'vehicle';
DELETE x FROM access x JOIN menu m ON m.id = x.form_id
WHERE m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'vehicle';

-- ---------------------------------------------------------------- Complain / Advice
-- Every role opens it (VIEW). Inside, the rank and role decide (ComplaintService.rights): JCOs and soldiers write
-- anonymously, Admin and officers read and reply, only SUPERADMIN sees who wrote.
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Complain / Advice', 'অভিযোগ / পরামর্শ', 4, '/complaint', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'complaint');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'complaint'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY NOT IN ('SUPERADMIN', 'ADMIN')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- ---------------------------------------------------------------- Coy-wise editing, Admin NCO (CoyAccess)
-- Manpower State, Duty Allotment, Parade State: SUPERADMIN, ADMIN, ADJT and BSM change every coy; a CSM only their own
-- coy. IPFT / RET: SUPERADMIN, ADMIN, TRG_CLK and BSM change every coy; a CSM and an ADMIN_NCO only their own coy.
-- Everyone else views. The coy of a CSM / Admin NCO account is member_info.coy, set on the user form ("Coy").
-- Admin NCO: a new role that opens what a USER opens.
INSERT INTO auth_role (AUTHORITY, IS_ACTIVE)
SELECT 'ADMIN_NCO', 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM auth_role WHERE AUTHORITY = 'ADMIN_NCO');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT n.ID, x.form_id, x.action_id, x.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM access x
JOIN auth_role u ON u.ID = x.role_id AND u.AUTHORITY = 'USER'
JOIN auth_role n ON n.AUTHORITY = 'ADMIN_NCO'
WHERE x.status = 1
  AND NOT EXISTS (SELECT 1 FROM access y WHERE y.role_id = n.ID AND y.form_id = x.form_id AND y.action_id = x.action_id);

-- BSM changes the Manpower State (EDIT); a CSM keeps VIEW and changes their own coy's members in the page.
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'manpower'
JOIN `action` a ON UPPER(a.en_name) = 'EDIT'
WHERE r.AUTHORITY = 'BSM'
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- The coys of the CSM accounts (change them on the user form). The Admin NCO BHQ account (nco.bhq, role Admin NCO,
-- coy BHQ) is made on the user form, so that its password is set there.
INSERT INTO member_info (user_id, coy, updated_at)
SELECT u.ID, v.coy, NOW()
FROM auth_user u
JOIN (SELECT 'csm.hq' AS n, 'HQ' AS coy UNION ALL SELECT 'csm.op', 'OP' UNION ALL SELECT 'csm.radio', 'RDO') v ON v.n = u.USERNAME
WHERE NOT EXISTS (SELECT 1 FROM member_info m WHERE m.user_id = u.ID);

-- The five demo logins of the original template (IT Head, PD, SrEng, Eng, Dev) are removed.
DELETE h FROM login_history h JOIN auth_user u ON u.ID = h.action_by
WHERE (u.USERNAME, u.FULL_NAME) IN (('IT Head', 'Mr IT Head'), ('PD', 'Mr Project Director'), ('SrEng', 'Me. Sr Engineer'), ('Eng', 'Mr Eng'), ('Dev', 'Mr Dev'));
DELETE ur FROM auth_user_auth_role ur JOIN auth_user u ON u.ID = ur.AUTH_USER_ID
WHERE (u.USERNAME, u.FULL_NAME) IN (('IT Head', 'Mr IT Head'), ('PD', 'Mr Project Director'), ('SrEng', 'Me. Sr Engineer'), ('Eng', 'Mr Eng'), ('Dev', 'Mr Dev'));
DELETE FROM auth_user
WHERE (USERNAME, FULL_NAME) IN (('IT Head', 'Mr IT Head'), ('PD', 'Mr Project Director'), ('SrEng', 'Me. Sr Engineer'), ('Eng', 'Mr Eng'), ('Dev', 'Mr Dev'));

-- ---------------------------------------------------------------- Leave: joining, extension / cancellation, balance
-- Two hidden menu rows (is_hide = 1) only carry permissions; the pages are inside Leave Management.
-- leave-joining EDIT: confirm a member's joining after leave (Adjt; ADMIN and SUPERADMIN always can).
-- leave-balance EDIT: set the yearly leave entitlements (ADMIN and SUPERADMIN always can; no other role by default).
-- Extension / cancellation requests are asked with leave ADD and decided with leave EDIT (the leave approvers), and
-- the BSM's leave-monitor VIEW also shows the calendar, reports and joining lists, read only. Tables leave_event and
-- leave_entitlement and the new leave_application columns are made by ddl-auto=update.
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Leave Joining', 'ছুটি থেকে যোগদান', 9, '/leave-joining', '', 'module', 'SIDE', 0, 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'leave-joining');
INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Leave Balance', 'ছুটির হিসাব', 9, '/leave-balance', '', 'module', 'SIDE', 0, 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'leave-balance');

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'leave-joining'
JOIN `action` a ON UPPER(a.en_name) IN ('VIEW', 'EDIT')
WHERE r.AUTHORITY IN ('ADMIN', 'ADJT')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'leave-balance'
JOIN `action` a ON UPPER(a.en_name) IN ('VIEW', 'EDIT')
WHERE r.AUTHORITY = 'ADMIN'
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);