CREATE TABLE access
(
    id            BIGINT AUTO_INCREMENT   NOT NULL,
    role_id       BIGINT NOT NULL,
    form_id       BIGINT NOT NULL,
    action_id     BIGINT NOT NULL,
    url           VARCHAR(255) NULL,
    status        BIT(1) NOT NULL,
    created_date  datetime(6)             NULL,
    created_by    BIGINT NOT NULL,
    modified_date timestamp DEFAULT NOW() NULL,
    modified_by   BIGINT NULL,
    CONSTRAINT pk_access PRIMARY KEY (id)
);

CREATE TABLE action
(
    id        BIGINT AUTO_INCREMENT NOT NULL,
    en_name   VARCHAR(255) NOT NULL,
    bn_name   VARCHAR(255) NOT NULL,
    is_active BIT(1)       NOT NULL,
    CONSTRAINT pk_action PRIMARY KEY (id)
);

CREATE TABLE menu
(
    id         BIGINT AUTO_INCREMENT NOT NULL,
    p_id       BIGINT NULL,
    en_name    VARCHAR(255) NULL,
    bn_name    VARCHAR(255) NULL,
    priority   INT NULL,
    url        VARCHAR(255) NOT NULL,
    icon       VARCHAR(255) NULL,
    menu_type  VARCHAR(255) NULL,
    color_code VARCHAR(255) NULL,
    is_dim     BIT(1) NULL,
    is_hide    BIT(1) NULL,
    is_active  BIT(1) NULL,
    CONSTRAINT pk_menu PRIMARY KEY (id)
);

CREATE TABLE revchanges
(
    rev        BIGINT NOT NULL,
    entityname VARCHAR(255) NULL
);

CREATE TABLE revinfo
(
    rev      BIGINT NOT NULL,
    revtstmp BIGINT NULL,
    CONSTRAINT pk_revinfo PRIMARY KEY (rev)
);

CREATE TABLE setup_org_appt
(
    id                     BIGINT AUTO_INCREMENT   NOT NULL,
    parent_organization_id BIGINT NOT NULL,
    parent_appointment_id  BIGINT NOT NULL,
    organization_id        BIGINT NULL,
    appointment_id         BIGINT NULL,
    wings_id               BIGINT NOT NULL,
    created_date           datetime(6)             NULL,
    created_by             BIGINT NULL,
    modified_date          timestamp DEFAULT NOW() NULL,
    modified_by            BIGINT NULL,
    CONSTRAINT pk_setuporgappt PRIMARY KEY (id)
);

ALTER TABLE appointment
    ADD is_active BIT(1) NULL;

ALTER TABLE revchanges
    ADD CONSTRAINT fk_revchanges_on_default_tracking_modified_entities_changelog FOREIGN KEY (rev) REFERENCES revinfo (rev);

DROP TABLE setuporgappt;

ALTER TABLE appointment
DROP
COLUMN isActive;

ALTER TABLE leave_type
DROP
COLUMN priority;

ALTER TABLE login_history
    MODIFY action_date timestamp NULL;

ALTER TABLE leave_application
    MODIFY applicant_signature VARCHAR (100000);

ALTER TABLE `organization`
DROP
COLUMN area_id;

ALTER TABLE `organization`
DROP
COLUMN div_id;

ALTER TABLE `organization`
DROP
COLUMN organization_type_id;

ALTER TABLE `organization`
DROP
COLUMN priority;

ALTER TABLE `organization`
    ADD area_id VARCHAR(255) NULL;

ALTER TABLE leave_application
    MODIFY authority_signature VARCHAR (100000);

ALTER TABLE auth_user
    MODIFY ba_no VARCHAR (255);

ALTER TABLE `organization`
    ADD div_id VARCHAR(255) NULL;

ALTER TABLE leave_application
    MODIFY document_no VARCHAR (255);

ALTER TABLE auth_user
    MODIFY email VARCHAR (30);

ALTER TABLE auth_user
    MODIFY email VARCHAR (30) NULL;

ALTER TABLE `rank`
DROP
COLUMN id;

ALTER TABLE `rank`
DROP
COLUMN priority;

ALTER TABLE `rank`
    ADD id BIGINT AUTO_INCREMENT NOT NULL PRIMARY KEY;

ALTER TABLE leave_type
    MODIFY is_active BIT (1) NULL;

ALTER TABLE `organization`
    MODIFY location VARCHAR (255);

ALTER TABLE auth_user
    MODIFY mobile VARCHAR (30) NULL;

ALTER TABLE appointment
    MODIFY modified_date timestamp NULL;

ALTER TABLE leave_application
    MODIFY modified_date timestamp NULL;

ALTER TABLE appointment
    MODIFY organization_id BIGINT NOT NULL;

ALTER TABLE `organization`
    MODIFY organization_id BIGINT NOT NULL;

ALTER TABLE `organization`
    ADD organization_type_id VARCHAR(255) NULL;

ALTER TABLE auth_user
    MODIFY own_organization_parent_id BIGINT NULL;

ALTER TABLE `organization`
    MODIFY parent_id BIGINT NOT NULL;

ALTER TABLE auth_user
    MODIFY photos VARCHAR (100000);

ALTER TABLE `organization`
    ADD priority VARCHAR(255) NULL;

ALTER TABLE `rank`
    ADD priority VARCHAR(255) NULL;

ALTER TABLE `rank`
    ADD is_active BIT(1) NULL;

ALTER TABLE `rank`
    CHANGE `name` `en_name` VARCHAR(255) CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL;

ALTER TABLE `rank`
    ADD bn_name VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL;

CREATE TABLE unit
(
    id        BIGINT AUTO_INCREMENT NOT NULL,
    en_name   VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
    bn_name   VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL,
    priority  VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL,
    is_active BIT(1) NULL,
    CONSTRAINT pk_unit PRIMARY KEY (id),
    CONSTRAINT uc_unit_en_name UNIQUE (en_name)
);

ALTER TABLE leave_type
    CHANGE `name` `en_name` VARCHAR(255) CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL;

ALTER TABLE leave_type
    ADD bn_name VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL;

ALTER TABLE appointment
    CHANGE `name` `en_name` VARCHAR(255) CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL;

ALTER TABLE appointment
    ADD bn_name VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL;

-- New nullable columns; ddl-auto=update should add these automatically on next boot,
-- included here only for documentation consistency with the rest of this file.
ALTER TABLE auth_role
    ADD BN_AUTHORITY VARCHAR(60) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL;

ALTER TABLE auth_role
    ADD IS_ACTIVE BIT(1) NULL;

-- ddl-auto=update added IS_ACTIVE above as NULLable with no default, so every AUTH_ROLE
-- row that existed before that boot (SUPERADMIN/ADMIN/USER) was left with IS_ACTIVE = NULL.
-- AuthRole.isActive is a primitive `boolean`, so Hibernate throws IllegalArgumentException
-- ("Can not set boolean field AuthRole.isActive to null value") hydrating any of those rows
-- -- this is what broke login (AuthUserServiceImpl.loadUserByUsername's eager AuthRole
-- fetch), RoleController (findAll/findById), and the AccessController page (also calls
-- authRoleService.findAll()). Backfill the legacy rows and lock the column so it can't
-- happen again on a future import/restore.
UPDATE auth_role SET IS_ACTIVE = 1 WHERE IS_ACTIVE IS NULL;

ALTER TABLE auth_role
    MODIFY IS_ACTIVE BIT(1) NOT NULL DEFAULT 1;

-- PSDTE's AUTH_ROLE.BNAUTHORITY is unique; AuthRole.bnAuthority is now unique=true as well.
-- ddl-auto=update does NOT add a unique key to a column that already exists, so add it explicitly
-- (existing NULLs are fine - MySQL allows any number of NULLs in a unique key).
ALTER TABLE auth_role
    ADD CONSTRAINT UK_auth_role_bn_authority UNIQUE (BN_AUTHORITY);

ALTER TABLE auth_user
    MODIFY signature VARCHAR (100000);

ALTER TABLE `organization`
    MODIFY unit_type VARCHAR (255);
-- Permission-driven sidebar/buttons need the four Actions and the Menu rows for the app modules; see
-- seed-auth-menu-access.sql (additive + idempotent, safe next to rows created on the Menu/Action screens).
