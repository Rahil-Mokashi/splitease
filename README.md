# SplitEase: Group Expense Splitter & Settlement System

[![CI](https://github.com/Rahil-Mokashi/splitease/actions/workflows/ci.yml/badge.svg)](https://github.com/Rahil-Mokashi/splitease/actions/workflows/ci.yml) [![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

Mini project, Skill Development Lab-II (CSBS, JSPM's RSCOE), A.Y. 2026-27.

SplitEase records shared expenses in a group (trip, flat, club event), splits each bill
**equally, by exact amounts or by percentage**, keeps a running balance for every member and
works out a **short list of payments** that settles everyone. For groups with up to 16 open
balances that list is proven to be the **fewest possible**; above that it is short, not proven.

![Settle-up Replay: one payment of the plan, drawn on a ring of members](docs/replay.png)

| Phone | Dark theme |
|---|---|
| ![Balances and settle-up on a phone](docs/phone.png) | ![Dashboard in the dark theme](docs/dashboard-dark.png) |

The screenshots show made-up demo data.

**What it does**
* **Settle-up Replay** draws the direct debts, then plays the plan one payment at a time, so people
  can see *why* the app says "Karan pays Aditi". The same steps are given as text.
* **Why this balance?** Select a name to see every bill and payment behind the number.
* Add, **edit**, delete and search bills; filter by category or payer; see spending by category.
* **Pay by UPI** opens the payer's own UPI app (or shows a QR code) with the details filled in.
  SplitEase makes no payment and cannot tell whether one happened: "Mark paid" stays a manual step.
* CSV export, light and dark themes, phone layout, keyboard use. Everything is bundled, so the page works offline.

> **Use it on your own machine only.** There is no login: anyone who can reach the server can read names,
> e-mails and UPI IDs and change or delete data. It is a lab project, not ready to be hosted.

| Layer | Technology |
|---|---|
| Front end | HTML5, CSS3, jQuery 3.7.1, AngularJS 1.8.3 (ngRoute) |
| Back end | Java 17+, Jakarta EE 10, JAX-RS (Jersey inside GlassFish) |
| Server | Eclipse GlassFish 7.x |
| Database | MySQL 8.x, via JDBC (MySQL Connector/J 8.4) |
| IDE / build | Apache NetBeans, Maven |

## 1. Set up the database
**Already have a SplitEase database?** Run `database/upgrade_v2.sql` once as root. It adds one empty column
(`users.upi_id`) and keeps your data. Without it the app still works, but UPI IDs cannot be saved.
Do **not** rerun `schema.sql`: it drops all tables.

**New database:**
1. Open MySQL Workbench (or `mysql -u root -p`).
2. Run `database/schema.sql`. It creates the database `splitease`, all 6 tables and an app user
   `splitease_app` / `Split@2026`.
3. (Optional) Run `database/sample_data.sql` to load demo data (7 people, 3 groups, 12 bills).
4. If you use other credentials, edit `src/main/resources/db.properties`, or set the environment variables
   `SPLITEASE_DB_URL`, `SPLITEASE_DB_USER` and `SPLITEASE_DB_PASSWORD` for the server. The defaults are for a local demo only.

## 2. Open and run in NetBeans
1. **File > Open Project** and select this `SplitEase` folder. NetBeans recognises it as a Maven web app.
2. Add GlassFish if it isn't added yet: **Tools > Servers > Add Server > GlassFish Server**,
   then point it at your GlassFish 7 folder. GlassFish 7 runs on JDK 17 or 21.
3. Right-click the project, open **Properties > Run**, and choose the GlassFish server.
4. Right-click the project and choose **Run**. Maven downloads the dependencies on the first build
   (an internet connection is needed once), runs the unit tests, builds `SplitEase.war` and deploys it.
5. The browser opens at **http://localhost:8080/SplitEase/**

## 3. REST API (base URL `/SplitEase/api`)
| Method | Path | Purpose |
|---|---|---|
| GET / POST | `/users` | list people / add a person |
| PUT | `/users/{id}/upi` | set or clear a UPI ID |
| GET / POST | `/groups` | list groups / create a group with members |
| GET / DELETE | `/groups/{id}` | group details / delete |
| POST | `/groups/{id}/members` | add a member |
| GET / POST | `/groups/{id}/expenses` | list / add an expense |
| PUT / DELETE | `/expenses/{id}` | edit / delete an expense |
| GET | `/groups/{id}/balances` | balances + settle-up plan (`method`, `greedyCount`, `provenMinimum` say how it was found) |
| GET | `/groups/{id}/settle-trace` | direct debts and the plan step by step, for the replay |
| GET | `/groups/{id}/members/{userId}/statement` | every bill and payment behind one balance |
| GET / POST | `/groups/{id}/settlements` | list / record a payment |
| GET | `/groups/{id}/export` | CSV summary |
| GET | `/stats` | dashboard totals |

Errors come back as JSON, for example `{"status":400,"error":"Percentages add up to 90% - they must total exactly 100%"}`.

## 4. How the settle-up plan is found
1. **Greedy** (`DebtSimplifier`): the person who owes the most pays the person who is owed the most, again and again.
   This is fast and needs at most n - 1 payments, but it is **not always the shortest list**. For the balances
   -6, -5, +1, -5, +6, +9 it makes 5 payments; 4 are enough.
2. **Exact** (`ExactSettler`): people whose balances add up to zero can settle among themselves with one payment fewer
   than their number. So the fewest payments come from the *most* such circles. A bitmask DP finds them in
   O(2^n * n), and greedy then runs inside each circle. It is used only when it beats the greedy plan.
3. The general problem is NP-hard, so above 16 open balances the greedy plan is shown without the "fewest" claim.

## 5. Tests
`mvn test` runs the JUnit 4 tests (splits, validation, CSV, both algorithms, replay, UPI link). The exact method is checked
against an independent brute-force search on random small groups.
On GitHub, CI also deploys the WAR on GlassFish 7 with MySQL 8, starts from the original database, runs the upgrade
and calls the API (`.github/smoke.sh`; it changes data, so point it only at a throw-away database).

## 6. Package structure
```
com.splitease
 ├─ rest       JAX-RS resources, exception mappers, SecurityHeadersFilter, ApplicationConfig (@ApplicationPath "api")
 ├─ service    validation and business rules (User, Group, Expense, Balance, Settlement, Export, Stats), UpiLink
 ├─ split      SplitStrategy (abstract) -> EqualSplit / ExactSplit / PercentSplit, SplitFactory, Money
 ├─ algo       DebtSimplifier (greedy, two priority queues), ExactSettler (bitmask DP), SettleTracer (replay data)
 ├─ dao        JDBC data access with PreparedStatement + transactions (DBUtil, *DAO)
 ├─ model      User, Group, Expense, Share, Settlement, Balance, Payment, SettlementPlan, SettleTrace,
 │             StatementLine, DashboardStats
 ├─ dto        request/response bodies (ExpenseRequest, GroupRequest, ParticipantInput, ErrorMessage)
 └─ exception  ApiException (carries the HTTP status)
webapp
 ├─ index.html          AngularJS shell (ng-app, ng-view)
 ├─ views/*.html        dashboard, group, people, replay, upi-edit
 ├─ js/app.js           routes, controllers, services, filters + jQuery helpers
 ├─ js/replay.js        Settle-up Replay (SVG)
 ├─ js/theme.js         light / dark theme
 ├─ css/style.css       responsive CSS3 layout
 └─ js/lib, fonts       jQuery, AngularJS, QR code generator, Inter font (bundled, so no internet needed)
```

## 7. Troubleshooting
* **"Cannot connect to the database"**: MySQL isn't running, or the user/password in `db.properties` is wrong.
* **Public Key Retrieval is not allowed**: this is already handled by `allowPublicKeyRetrieval=true` in the URL.
* **Port 8080 busy**: change the HTTP port of GlassFish in NetBeans (Services > Servers > GlassFish > Properties).
* **"Run database/upgrade_v2.sql once to store UPI IDs"**: see section 1.

## 8. Known limits
* No login (see the warning at the top), one currency (INR), and a recorded payment cannot be undone in the app.
* AngularJS 1.x no longer gets updates from its makers. It is kept because this lab project is built on it.
* QR codes are drawn by [qrcode-generator](https://github.com/kazuhikoarase/qrcode-generator) 2.0.4 by Kazuhiko Arase (MIT licence).
  "QR Code" is a registered trademark of DENSO WAVE INCORPORATED.
