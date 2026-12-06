-- Removes the Criminal Profile and Monitoring modules from the database: their menus, the menu permissions
-- (ACCESS) and their tables. Person Entry goes too: only Monitoring used it. Their code is no longer in the
-- project, so the menus would only lead to pages that do not exist.
--
-- This deletes data and cannot be undone. Take a backup first, for example:
--   mysqldump -u root -p ums criminal_profile criminal_profile_fingerprint criminal_profile_photo person_entry > criminal-profile-backup.sql
-- Safe to run again: a second run changes nothing.

-- ---------------------------------------------------------------- MENUS
-- MENU.url is also the permission key in ACCESS. These menus have no sub-menus.
DELETE FROM access
 WHERE TRIM(LEADING '/' FROM TRIM(url)) IN ('criminalProfile', 'monitoring', 'personEntry')
    OR form_id IN (SELECT id FROM menu WHERE TRIM(LEADING '/' FROM TRIM(url)) IN ('criminalProfile', 'monitoring', 'personEntry'));

DELETE FROM menu
 WHERE TRIM(LEADING '/' FROM TRIM(url)) IN ('criminalProfile', 'monitoring', 'personEntry');

-- ---------------------------------------------------------------- TABLES
-- The photo and fingerprint tables first: they point at criminal_profile.
DROP TABLE IF EXISTS criminal_profile_photo;
DROP TABLE IF EXISTS criminal_profile_fingerprint;
DROP TABLE IF EXISTS criminal_profile;
DROP TABLE IF EXISTS person_entry;

-- ---------------------------------------------------------------- MASTER DATA
-- Risk levels (Low / Medium / High) only described a criminal profile.
DELETE FROM master_data WHERE category = 'RISK_LEVEL';
