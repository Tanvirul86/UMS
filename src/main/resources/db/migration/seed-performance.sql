-- Performance (PerformanceController, menu url "performance"): Course Results (the Trg Clk enters members' course
-- results) and APR (from the master sheet). Adds the TRG_CLK role, the side-menu entry and its access.
-- Seen by TRG_CLK, ADJT and COY_COMD here; SUPERADMIN and ADMIN see every menu; officers (role USER) open it from the
-- Task Performance Report. Additive + idempotent: re-running it changes nothing.
-- Tables course_result and member_apr, and member_info.skill, are made by ddl-auto=update.
-- Make the Trg Clk user on the user form, role TRG_CLK.
-- Run it as UTF-8, or the Bangla menu name is stored garbled: mysql --default-character-set=utf8mb4 ... < this file

INSERT INTO auth_role (AUTHORITY, BN_AUTHORITY, IS_ACTIVE)
SELECT 'TRG_CLK', NULL, 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM auth_role WHERE AUTHORITY = 'TRG_CLK');

-- the earlier "Course Results" entry becomes Performance
UPDATE menu SET en_name = 'Performance', bn_name = 'পারফরম্যান্স', url = '/performance'
WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'course-result'
  AND NOT EXISTS (SELECT 1 FROM (SELECT url FROM menu) m WHERE TRIM(LEADING '/' FROM TRIM(m.url)) = 'performance');

INSERT INTO menu (p_id, en_name, bn_name, priority, url, icon, menu_type, menu_position, is_dim, is_hide, is_active)
SELECT NULL, 'Performance', 'পারফরম্যান্স', 7, '/performance', '', 'module', 'SIDE', 0, 0, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) = 'performance');

UPDATE access x JOIN menu m ON m.id = x.form_id SET x.url = m.url
WHERE TRIM(LEADING '/' FROM TRIM(m.url)) = 'performance' AND x.url <> m.url;

INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT r.ID, m.id, a.id, m.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM auth_role r
JOIN menu m ON m.p_id IS NULL AND TRIM(LEADING '/' FROM TRIM(m.url)) = 'performance'
JOIN `action` a ON UPPER(a.en_name) = 'VIEW'
WHERE r.AUTHORITY IN ('TRG_CLK', 'ADJT', 'COY_COMD')
  AND NOT EXISTS (SELECT 1 FROM access x WHERE x.role_id = r.ID AND x.form_id = m.id AND x.action_id = a.id);

-- TRG_CLK reads the other modules the way USER does (VIEW only).
INSERT INTO access (role_id, form_id, action_id, url, status, created_date, created_by)
SELECT t.ID, x.form_id, x.action_id, x.url, 1, NOW(), (SELECT MIN(ID) FROM auth_user)
FROM access x
JOIN auth_role u ON u.ID = x.role_id AND u.AUTHORITY = 'USER'
JOIN `action` a ON a.id = x.action_id AND UPPER(a.en_name) = 'VIEW'
JOIN auth_role t ON t.AUTHORITY = 'TRG_CLK'
WHERE NOT EXISTS (SELECT 1 FROM access y WHERE y.role_id = t.ID AND y.form_id = x.form_id AND y.action_id = x.action_id);
