# Running UMS live

## Environment variables (Windows user variables)

| Name | What |
|---|---|
| `UMS_DB_PASSWORD` | password of the limited MySQL account `ums_app` |
| `UMS_SSL_KEYSTORE`, `UMS_SSL_PASSWORD` | HTTPS certificate (PKCS12); `start-prod.ps1` makes a self-signed one if not set |
| `DB_PASSWORD` | MySQL root password, only for `test-restore.ps1`; the app does not use it |

On a new server, as MySQL root:

```sql
CREATE DATABASE ums CHARACTER SET utf8mb4;
CREATE USER 'ums_app'@'localhost' IDENTIFIED BY '<strong password>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, SHOW VIEW, TRIGGER, LOCK TABLES
  ON ums.* TO 'ums_app'@'localhost';
```

`setx UMS_DB_PASSWORD "<strong password>"`, then open a new terminal.

## Start

- Development (HTTP): `mvn spring-boot:run`, http://localhost:8080/ums
- Live (HTTPS): `powershell -ExecutionPolicy Bypass -File deploy\start-prod.ps1 -HostName <server name> -Build`

Do not open port 8080 on the network. Stop the development app before building.

## Backup

- `backup-db.ps1`: dump to `%USERPROFILE%\ums-backups`, keeps 30 days, result in `backup.log`
- `test-restore.ps1`: restores the newest backup into a separate database and compares it with the live one

Copy the backups to another disk regularly: a backup on the same computer is lost with it.
