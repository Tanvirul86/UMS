-- Removes the Calendar, Leave Application, Leave Type, Organization, Appointment and SetupOrgAppt (Flow Setup)
-- modules from the database. Their code was removed; this cleans up the menu rows, their access rows and tables.
-- Take a backup first. auth_user.organization_id / own_organization_id / appointment_id / authority_Id /
-- own_organization_parent_id are kept (plain columns, no foreign keys).

SET @urls = 'leaveType,organization,appointment,profile/authority-signature-mapping-list,setupOrgAppt,leaveApplication,calendar';

-- access rows for those menus
DELETE x FROM access x
JOIN menu m ON m.id = x.form_id
WHERE FIND_IN_SET(TRIM(LEADING '/' FROM TRIM(m.url)), @urls) > 0;

-- the menus themselves
DELETE FROM menu
WHERE FIND_IN_SET(TRIM(LEADING '/' FROM TRIM(url)), @urls) > 0;

-- module tables
DROP TABLE IF EXISTS leave_application;
DROP TABLE IF EXISTS leave_type;
DROP TABLE IF EXISTS setuporgappt;
DROP TABLE IF EXISTS appointment;
DROP TABLE IF EXISTS organization;
