# UMS

Unit Management System: Spring Boot 3, Thymeleaf, MySQL. Runs at `/ums`.
How to run it and put it live: [deploy/README.md](deploy/README.md).

## Where the code is

Every feature module keeps all of its Java classes in one package: the controller, the service,
the entities and the repositories. Its pages are in the templates folder with the matching name.

```
src/main/java/ums/
  config/          application start, security (ConfigAuth), web config, scheduling
  common/          shared helpers: Collective, Response, Gender, error page controller
  auth/            login, users, roles, menus, access rights (controller, model, repo, service)
  dashboard/       home page and its numbers
  notification/    bell notifications
  master/          rank and unit master data
  module/          one package per feature, listed below

src/main/resources/
  templates/       pages, one folder per module (main.html is the page frame)
  static/          css, js, images, AdminLTE plugins in use
  db/migration/    SQL seeds (menus, modules)
  application*.yml settings; -dev for mvn spring-boot:run, -prod for the live server
```

| Module | Java package | Pages | Menu url |
|---|---|---|---|
| Complain / Advice (anonymous) | `module/complaint` | `templates/complaint` | `/complaint` |
| Daily Orders | `module/dailyorder` | `templates/daily-orders` | `/daily-orders` |
| Duty Allot | `module/dutyallot` | `templates/duty-allot` | `/duty-allot` |
| Event Update | `module/eventupdate` | `templates/event-update` | `/event-update` |
| Gallery | `module/gallery` | `templates/gallery` | `/gallery` |
| Important Events | `module/impevent` | `templates/imp-events` | `/imp-events` |
| Leave | `module/leave` | `templates/leave` | `/leave` |
| Manpower State (+ master sheet, member photos, biodata) | `module/manpower` | `templates/manpower` | `/manpower` |
| IPFT / RET State (part of Manpower State) | `module/manpower` (`FitnessTest*`) | `templates/manpower/tests.html` | `/manpower/tests` |
| Officers list | `module/officers` | `templates/officers` | `/officers` |
| Out Pass | `module/outpass` | `templates/outpass` | `/outpass` |
| Parade State | `module/paradestate` | `templates/parade-state` | `/parade-state` |
| Performance (courses, APR) | `module/performance` | `templates/performance` | `/performance` |
| Sig Eqpt | `module/sigeqpt` | `templates/sig-eqpt` | `/sig-eqpt` |
| Task Management | `module/task` | `templates/task` | `/task` |
| Unit Documents (TOE, PDFs) | `module/unitdocument` | `templates/document` | `/toe` |
| Unit Duty | `module/unitduty` | `templates/unit-duty` | `/unit-duty` |
| Unit History | `module/unithistory` | `templates/unit-history` | `/unit-history` |
| Unit Strength | `module/unitstrength` | `templates/unit-strength` | `/unit-strength` |

## Adding a module

1. Make `src/main/java/ums/module/<name>/` with its controller, service, entities and repositories.
   Spring finds them on its own (`Application` scans all of `ums`).
2. Put its pages in `src/main/resources/templates/<name>/`.
3. Add its menu row to `db/migration/seed-unit-modules.sql` and its access in `auth`.

## Who changes what (coy-wise)

`module/manpower/CoyAccess.java` decides it.

| | Every coy | Own coy only | Everyone else |
|---|---|---|---|
| Manpower State, Duty Allotment, Parade State | SuperAdmin, Admin, Adjt, BSM | CSM | view |
| IPFT / RET | SuperAdmin, Admin, Trg Clk, BSM | CSM, Admin NCO | view |

The coy of a CSM or Admin NCO account is set on the user form ("Coy"). In Duty Allotment a CSM changes only their
coy's members (add, keep, replace, remove, leave out); duties, requirements, auto allot and clearing a day stay with the
BSM, Adjt and Admin.
