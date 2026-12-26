# AI Log — TechMarket

This file records how AI assistance was used to build TechMarket, as the capstone brief requires: the prompts, the changes that were accepted, the suggestions that were rejected, and how the work was verified.

- **Assistant:** Claude Code (VS Code extension) on Windows 11. The assistant read and wrote the project files and ran commands (Maven, javac/java, git) on the student's computer.
- **Models:** Claude Sonnet 5.5 from the start of the session until 2026-12-24 23:54. After that, Claude Opus 5.5 until 2026-12-26 02:45, and Claude Opus 5.6 since then: for the end of the Stage 8 verification and all of Stage 9 to Stage 14. The student switched models with `/model opus`, first during Stage 2 and again on 2026-12-26 at 02:41.
- **Sources for this log:** the Claude Code session transcript and `git log`. All times are local (UTC+6). The prompts are summarised; short quotes are marked.
- **Commits:** every commit was made by the assistant, with the student's existing git identity. Each commit message ends with a `Co-Authored-By` line that names the Claude model. Up to `d206bad` (Stage 4) the assistant committed right after the work. Since Prompt 5 it makes a commit or a push only with the student's explicit permission: Stage 5 and Stage 6 stayed uncommitted until Prompt 8 allowed two commits, `d047c1d` and `e30d6a0`; Prompt 9 then allowed the push, made on 2026-12-25 at 19:44, and Prompt 10 one more commit, `2c4584a` (this log), pushed at 19:51. Stage 7 and the Prompt 12 fix were committed together as `5b274da` on 2026-12-26 at 02:16, with the student's permission (Prompt 13), and not pushed. Stage 8 and Stage 9 stayed uncommitted, as Prompts 14 and 16 required, until Prompt 17 allowed one local commit for both (`07be77f`, "Complete Reports and Backup/Restore modules"); Prompt 17 forbade a push by the assistant. The student pushed `5b274da` and `07be77f` to GitHub afterwards. Stage 10 stayed uncommitted until Prompt 19 allowed one local commit ("Add project README and user documentation", `a2c9118`); Prompt 19 forbade a push by the assistant, and the student pushed it afterwards. Stage 11 and Stage 12 stayed uncommitted until Prompt 25 allowed three commits and a push (see Stage 12). Stage 13 stayed uncommitted until Prompt 28 allowed one local commit ("Add category sales, inventory value and low-stock reports"); Prompt 28 forbade a push. Stage 14 was committed locally in steps, each with the student's permission: `69cc514`, `e06b427`, `fd29adb`, `15abe9e`, and the last step ("Release version 1.1.0 with new installer settings, README and user guide") after Prompt 35. Prompt 35 also allowed the push of Stage 13 and Stage 14. Commit dates are the real times of the commits; none were backdated.
- **Data safety:** no test was meant to use the student's real database (`~/.techmarket/techmarket.db`), but one did: in Stage 11, on 2026-12-26 at 17:36, a test script pressed buttons in the wrong window and saved one invented customer there. The student deleted it; see "Incident" in Stage 11. After that the assistant only read the bytes of the file: once to check that the customer was gone, and several times to compare its checksum before and after the uninstallation tests. Every other test and test run that needed a database used a temporary database file (JUnit temporary folders or scratch files outside the project).

The brief splits the work into 8 phases. The student's prompts did not follow that order exactly, so this log is organised by prompt ("stages") and notes which brief phases each stage covers.

## Timeline

| Local time | Event |
|---|---|
| 2026-12-24 23:16 | Prompt 1: the full capstone brief (English) |
| 2026-12-24 23:22 | Commit `40dca06` (Stage 1) |
| 2026-12-24 23:50 | Prompt 2: development prompt (Russian, text cut off at the end) |
| 2026-12-24 23:50 | The assistant asked 2 questions; the student answered |
| 2026-12-24 23:54 | The student switched the model to Claude Opus 5.5 |
| 2026-12-25 00:02 | Commits `cc5e591`, `7ed5075`, `fc368cb`, `08f212c`, `c561d8c` (Stage 2) |
| 2026-12-25 00:06 | Prompt 3: Products module (Russian) |
| 2026-12-25 00:32 | Commits `d9ba4bf`, `a420df5`, `d955c5d` (Stage 3) |
| 2026-12-25 00:45 | Commit `5a538a8`: PreparedStatement fix found while writing this log |
| 2026-12-25 00:47 | Commit `01ab713`: this file |
| 2026-12-25 00:51 | Prompt 4: Categories module (Russian) |
| 2026-12-25 01:02 | Commit `2a8f099` (Stage 4: shared table and search helpers) |
| 2026-12-25 01:06 | Commit `7abdf82` (Stage 4: category data layer) |
| 2026-12-25 01:16 | Commit `36bc3b5` (Stage 4: Categories page) |
| 2026-12-25 01:19 | Commit `d206bad`: Stage 4 added to this file |
| 2026-12-25 01:26 | The student pushed `main` (up to `d206bad`) to a GitHub remote, `origin` |
| 2026-12-25 01:31 | Prompt 5: Customers module (Russian) |
| 2026-12-25 | Stage 5 finished and added to this file; not committed (waiting for the student's permission) |
| 2026-12-25 18:45 | Prompt 6: one administrator account (Russian) |
| 2026-12-25 19:10 | Prompt 7: finish the Stage 6 checks (Russian) |
| 2026-12-25 | Stage 6 finished and added to this file; not committed (waiting for the student's permission) |
| 2026-12-25 19:34 | Prompt 8: two commits, one for Stage 5 and one for Stage 6 (Russian) |
| 2026-12-25 19:37 | Commit `d047c1d` (Stage 5: Customers module) |
| 2026-12-25 19:39 | Commit `e30d6a0` (Stage 6: one administrator account) |
| 2026-12-25 19:44 | Prompt 9: push the two commits (Russian) |
| 2026-12-25 19:44 | The assistant pushed `main` (up to `e30d6a0`) to `origin`; GitHub `main` then pointed to `e30d6a0`, the same commit as `HEAD` and `origin/main` |
| 2026-12-25 19:48 | Prompt 10: record the push in this file (Russian) |
| 2026-12-25 19:51 | Commit `2c4584a`: the push recorded in this file |
| 2026-12-25 19:51 | The assistant pushed `main` (up to `2c4584a`) to `origin` |
| 2026-12-25 19:55 | Prompt 11: Orders module (English) |
| 2026-12-26 | Stage 7 finished and added to this file; not committed (waiting for the student's permission) |
| 2026-12-26 00:20 | Prompt 12: Stage 7 review — protect the stock from the product form, strengthen the test of the stock UPDATE (English) |
| 2026-12-26 | The Prompt 12 fix finished and added to this file; not committed (waiting for the student's permission) |
| 2026-12-26 02:15 | Prompt 13: one local commit for Stage 7 and Prompt 12, no push (English) |
| 2026-12-26 02:16 | Commit `5b274da` (Stage 7 and the Prompt 12 fix); not pushed |
| 2026-12-26 02:21 | Prompt 14: Reports module (English) |
| 2026-12-26 02:41 | Prompt 15: finish the Stage 8 verification and this section; no new feature, no commit (English) |
| 2026-12-26 | Stage 8 finished and added to this file; not committed (Prompt 14 forbids a commit) |
| 2026-12-26 15:18 | Prompt 16: Backup & Restore (English) |
| 2026-12-26 | Stage 9 finished and added to this file; not committed (Prompt 16 forbids a commit) |
| 2026-12-26 17:00 | Prompt 17: one local commit for Stage 8 and Stage 9, no push (English) |
| 2026-12-26 17:02 | Commit `07be77f` (Stage 8 and Stage 9) |
| 2026-12-26 | The student pushed `main` (up to `07be77f`) to `origin`; the assistant saw this at the start of Stage 10 and does not know the exact time |
| 2026-12-26 17:06 | Prompt 18: project documentation (English, text cut off at the end) |
| 2026-12-26 | Stage 10 finished and added to this file; not committed (waiting for the student's review) |
| 2026-12-26 17:19 | Prompt 19: one local commit for Stage 10, no push (English) |
| 2026-12-26 17:19 | Commit `a2c9118` (Stage 10) |
| 2026-12-26 | The student pushed `a2c9118` to `origin`; the assistant saw this at the start of Stage 11 |
| 2026-12-26 17:22 | Prompt 20: Windows installer (English) |
| 2026-12-26 17:36 | Incident: a test script saved an invented customer in the student's real database; tests stopped (see Stage 11) |
| 2026-12-26 17:46 | Prompt 21: continue Stage 11 with stricter safety rules (English); the student had deleted the customer |
| 2026-12-26 | Stage 11 finished and added to this file; not committed (waiting for the student's review) |
| 2026-12-26 18:09 | Prompt 22: update the user guide for the installer (Russian) |
| 2026-12-26 18:15 | Prompt 23: keep the source of the user guide in the repository (Russian) |
| 2026-12-26 18:20 | Prompt 24: audit before the commits, no changes (Russian) |
| 2026-12-26 18:28 | Prompt 25: correct this file, three commits, push (Russian) |
| 2026-12-26 | The three commits were pushed; GitHub `main` pointed to `decf289`, the same commit as `HEAD` |
| 2026-12-26 18:33 | Prompt 26: complete the Reports page as the brief asks (Russian) |
| 2026-12-26 | Stage 13 finished and added to this file; not committed (waiting for the student's review) |
| 2026-12-26 18:52 | Prompt 27: build the installer again, check the application, final check (Russian) |
| 2026-12-26 19:06 | Prompt 28: one local commit for Stage 13, no push; prepare a plan for Stage 14, a new design and seven languages (English) |
| 2026-12-26 19:07 | Commit `cc6f812` (Stage 13); not pushed |
| 2026-12-26 19:14 | Prompt 29: the student approved the plan with "да" (yes); Stage 14 step 1 started |
| 2026-12-26 19:49 | Prompt 30: extra check of the dark design on all screens before the commit (Russian) |
| 2026-12-26 20:21 | Prompt 31: one local commit of step 1, then step 2 (Russian). Commit `69cc514` |
| 2026-12-26 22:11 | Prompt 32: one local commit of step 2, then step 3, seven languages (Russian). Commit `e06b427` |
| 2026-12-26 23:13 | Prompt 33: one local commit of step 3, then step 4, a general check (Russian). Commit `fd29adb` at 23:14 |
| 2026-12-27 00:01 | Prompt 34: one local commit of step 4, then step 5: installer, repository and user guide; no push, no release (Russian). Commit `15abe9e` |
| 2026-12-27 | Stage 14 finished and added to this file; step 5 not committed (waiting for the student's review) |
| 2026-12-27 01:08 | Prompt 35: the student allowed one local commit of step 5 and the push of all six new commits to GitHub `main` (Russian) |

---

## Stage 1 — Project setup (brief Phase 1)

**Prompt 1** (Claude Sonnet 5.5). The complete capstone brief: Java 25 LTS, JavaFX 25, FXML, CSS, SQLite (`org.xerial:sqlite-jdbc:3.51.2.0`), JDBC, Maven, Git/GitHub; the module, security, database, documentation and installer requirements; at least 30 commits on at least 10 different days; and an 8-phase workflow with the student's approval after each phase. The prompt asked for Phase 1 only.

**What the assistant did**
- Checked the environment. JDK 25.0.4.1 and Git were installed; Maven was not. The assistant downloaded Maven 3.9.11 from Maven Central into `%USERPROFILE%\tools` (not added to PATH).
- Created the Maven project: `pom.xml` (Java 25, JavaFX 25.0.2, sqlite-jdbc 3.51.2.0, JUnit 5), `module-info.java`, the package structure from the brief, `App`, `Launcher` (jpackage needs a main class that does not extend `Application`), a start window that showed the Java, JavaFX and SQLite versions, and `.gitignore` (`target/`, `*.db`).

**Problems found and fixed**
- The first compile failed because of a wrong module name for sqlite-jdbc. The jar's real module name is `org.xerial.sqlitejdbc`.
- `mvn javafx:run` failed with `InvalidPathException`. The project folder has a Cyrillic name ("Новая папка") and Windows uses code page 1252 for programs on this computer. The assistant created an ASCII directory junction, `%USERPROFILE%\TechMarket`, that points to the project folder. Maven commands are run from there.

**Verification:** the app was started with `mvn javafx:run` from the junction. A desktop screenshot showed the window with Java 25.0.4.1, JavaFX 25.0.2 and SQLite 3.51.2.

**Suggestions to the student (not answered yet):** rename the project folder to an ASCII name; add the Maven Wrapper; confirm the git name and email used for commits.

**Student's response:** sent Prompt 2 without commenting on Stage 1.

---

## Stage 2 — Authentication, light UI, database and dashboard (brief Phases 2–4)

**Prompt 2** (in Russian; the text ends mid-sentence at "Не оставляй кнопки без функцион…", "Do not leave buttons without function…"). Its requirements:
- Continue the existing project with Java 25, **JavaFX 27**, FXML, CSS and SQLite through JDBC. Quote: "do not use Maven or Gradle … the project already runs manually with javac and java".
- A light, mostly white SaaS-style interface with a given palette: background #F7F8FA, surfaces #FFFFFF, text #172033 and #718096, accent #2563EB, borders #E5E7EB, success #16A34A, errors #DC2626.
- A sidebar (Dashboard, Products, Categories, Customers, Orders, Reports, Settings, Logout) and a top bar (logo, app name, current user).
- Full registration and login: unique username, password of at least 8 characters, the message "Invalid username or password", a 30-second lock after 5 failed attempts, and the Dashboard after login.
- Security: PBKDF2 hashing, no plaintext passwords, no passwords in logs, PreparedStatement.
- A Dashboard with Total Products, Total Customers, Total Orders, Total Revenue, Low Stock Products, Recent Orders and a Sales Overview chart (JavaFX Charts).
- Keep the package structure, study the existing files first, don't delete working code, don't create duplicate classes.

Compared with the brief, this prompt changed three things: a light sidebar instead of a dark one, JavaFX 27 instead of 25, and "no Maven" instead of Maven. Registration, login and the Dashboard need the security and database layers, so this stage also covered brief Phases 3 and 4.

**Questions asked by the assistant (Claude Sonnet 5.5)**

| Question | Assistant's recommendation | Student's answer |
|---|---|---|
| The prompt says "no Maven", but the project and the brief use Maven. Which build setup? | Keep Maven and add helper scripts | **Support both** (Maven and javac/java scripts) |
| The prompt says JavaFX 27, the brief says JavaFX 25. Which version? | JavaFX 25.0.2 | **JavaFX 27** |

The student rejected both recommendations, and the assistant implemented the student's choices.

**What the assistant did**
- **Build:**
  - Upgraded to JavaFX 27.0.1, the latest 27 release on Maven Central at that time, and kept `pom.xml`.
  - Added three scripts: `scripts/setup-libs.ps1` downloads the JavaFX and sqlite-jdbc jars into `lib/`, `scripts/build.ps1` compiles with javac, and `scripts/run.ps1` starts the app with java (optional `-Db <file>` for another database file).
  - The scripts use relative paths, so they also work from the Cyrillic folder.
- **Database:**
  - The six tables (`users`, `categories`, `products`, `customers`, `orders`, `order_items`) with primary and foreign keys.
  - `PRAGMA foreign_keys = ON` on every connection.
  - The database file is `~/.techmarket/techmarket.db`; `-Dtechmarket.db=<file>` overrides it for testing.
  - The DAO classes use PreparedStatement and try-with-resources. One fixed query in `UserDao` still used a plain `Statement`; it was found and fixed in Stage 3.
- **Security:**
  - `PasswordUtil`: PBKDF2WithHmacSHA256, 600,000 iterations, random salt, constant-time comparison.
  - `Crypto`: AES/GCM/NoPadding, random 12-byte IV, 128-bit tag.
  - `LoginLockout`: 30 seconds after 5 consecutive failures.
  - `Session`: the user and the AES key are kept only in memory and wiped on logout and when the app closes. The AES key is derived from the password with a separate key salt.
  - `AuthService` gives the same message for an unknown user and a wrong password.
- **UI:**
  - Registration (opens automatically on the first run) and login with a lockout countdown.
  - The main shell with a white sidebar and a top bar.
  - The Dashboard: five statistic cards, a monthly sales `BarChart`, and low-stock and recent-orders tables (SQL JOINs).
  - The Stage 1 start window was removed.
- **Tests:** 23 JUnit tests. They cover password hashing, the AES-GCM round trip and tamper detection, lockout timing, registration and login rules, dashboard JOIN queries, foreign-key enforcement, and loading of the registration, login and Dashboard screens.

**Problems found during verification and fixed**
- `text="$0.00"` in `dashboard.fxml`: FXML reads `$` as a variable reference, so the Dashboard did not load. The smoke test found it; the text is now escaped as `\$0.00`.
- The Dashboard headings and numbers were invisible (white text on a transparent background). Fixed in CSS.
- The registration heading and some table columns were cut off, and the chart axis had no `$`. Fixed.
- `mvn clean` could not delete a locked `target/` folder, so it was deleted manually.
- A sqlite-jdbc jar that was already in `lib/` was checked against the SHA-1 published on Maven Central. It matched.

**Verification**
- `mvn test`: 23 tests, 0 failures.
- `scripts/build.ps1`: build OK.
- The app was started with `scripts/run.ps1` on a temporary database file.
- The registration, login and Dashboard screens were rendered off-screen to PNG files and reviewed. For the Dashboard picture, sample rows were inserted into a temporary database only.
- While the assistant was trying to drive its test window with simulated input, the window appeared on the student's screen and the student typed a username into it. That account went only into the temporary database. The assistant stopped driving the visible window and used off-screen rendering instead.

**Not verified:** the lockout countdown on the login screen (the lockout rules themselves are unit-tested), and use with a real mouse and keyboard.

**Known gap reported to the student:** the sidebar items other than Dashboard opened a placeholder page ("The … module is built in the next development phase").

**Attribution note:** the five Stage 2 commits end with `Co-Authored-By: Claude Sonnet 5.5`. The transcript shows that the model changed to Claude Opus 5.5 at 23:54, so most of Stage 2 was produced by Opus. That includes everything from 23:55 on: the tests, the fixes and the commits. The commits were not rewritten; this note is the correction.

**Student's response:** sent Prompt 3 without commenting on Stage 2.

---

## Stage 3 — Products module (part of brief Phase 5)

**Prompt 3** (Claude Opus 5.5; in Russian). Its requirements:
- A complete Products module: create, read, update and delete.
- A JavaFX TableView, search by product name and a category filter.
- Fields: name, category, price, quantity in stock, minimum stock.
- Validation of every field.
- A confirmation Alert before delete, and a table refresh after every change.
- Use the existing DAO/Model/Service/Controller/Database layers, with PreparedStatement for all SQL.
- Don't break authentication or the Dashboard.
- Automated tests for Products, and no non-working buttons or stubs.
- Study the architecture first and don't rewrite working parts.
- Afterwards: run all tests, fix errors, check the UI, update AI_LOG.md, and list the changed files with manual test steps.
- Quote: "Do not create fake Git commits and do not claim that features were tested if they were not."

**What the assistant did**
- **Data layer:**
  - `SqlErrors` and `ConstraintViolationException` turn SQLite constraint errors into UNIQUE, FOREIGN_KEY or OTHER.
  - `SqlFunctions` registers a `unicode_lower()` SQL function on every connection. SQLite's own `lower()` and `LIKE` only fold ASCII letters, so searching for Cyrillic names would otherwise be case-sensitive.
  - `CategoryDao`, and `ProductDao`: search by name with an optional category filter (LIKE wildcards in the input are escaped), plus insert, update and delete. Results are joined with the category name.
- **Models:** `Category`, `Product`, `ProductInput`, and `StockStatus` (In stock, Low stock, Out of stock).
- **Services:**
  - `ProductService` validates every field with its own message:
    - name: 2 to 100 characters, unique ignoring case;
    - category: required;
    - price: a number greater than 0 and at most 1,000,000, with at most 2 decimals; a comma is accepted as the decimal separator;
    - quantity and minimum stock: whole numbers from 0 to 1,000,000.
  - A product that is part of an order cannot be deleted. The foreign key blocks the delete and the user gets a clear message.
  - `CategoryService` creates categories with a unique name.
  - `ValidationException` carries the per-field messages.
- **UI:**
  - The Products page:
    - a sortable table: Product, Category, Price, In stock, Min. stock, a Status badge, and Edit/Delete buttons;
    - live search, a category filter, "Clear filters", a product count and empty-table messages;
    - double-click or Enter edits a row; the Delete key deletes it.
  - The Add/Edit product dialog shows a message under each invalid field and stays open until the input is valid.
  - A small "New category" dialog inside the product form. A product needs a category, and the Categories module is not built yet.
  - The delete confirmation has **Cancel** as its default button.
  - Shared helpers: `FormDialog`, `Alerts`, `FieldErrors`, `Flash`, `Converters`. Dialog buttons use English text; the built-in buttons follow the Windows language and would appear in Russian.
- **Existing files changed:**
  - `Database` registers the SQL function.
  - `UserDao` uses the shared UNIQUE check.
  - `AppContext` creates the new services.
  - `Navigator` and `App` share the stylesheet.
  - `Format` formats `BigDecimal` money.
  - `MainController`: the Products menu item now opens the real page.
  - `app.css` has styles for tables, forms, dialogs and badges.
  - `ScreensSmokeTest` also opens Products.
- **Tests:** 56 new tests, plus the helper class `FxTestSupport`:
  - `ProductDaoTest` 10, `CategoryDaoTest` 3, `ProductServiceTest` 22, `CategoryServiceTest` 3;
  - `ProductsScreenTest` 10, `ProductFormDialogTest` 7, `CategoryFormDialogTest` 1.

  The UI tests drive the real controls without opening windows. A small interface lets the tests replace the dialogs.

**Problems found during verification and fixed**
- Two tests failed. SQLite reports a delete blocked by `ON DELETE RESTRICT` as `SQLITE_CONSTRAINT_TRIGGER`, not as a foreign-key error. `SqlErrors` now also recognises the message "FOREIGN KEY constraint failed".
- After validation errors appeared, the product dialog's window did not grow, so the Save and Cancel buttons were cut off. The window now resizes to fit. An end-to-end check for this failed before the fix and passed after it.
- Selected table rows showed vertical cell borders. Fixed in CSS.
- In the delete confirmation both buttons looked like primary buttons. Cancel is now styled as a neutral button.
- The field label "In stock *" did not match the error message "Quantity is required". The label is now "Quantity in stock *".
- Dialogs could not see the theme's CSS variables, which were defined only on `.root`. They are now also defined on `.dialog-pane`.
- **Found while writing this log:**
  - `UserDao.anyUserExists()` and the PRAGMA and schema code in `Database` still used a plain `Statement`. None of them takes user input, but that breaks the rule that all SQL goes through PreparedStatement.
  - The message of commit `7ed5075` had described `UserDao` as PreparedStatement-only, which was not accurate.
  - All three now use PreparedStatement (commit `5a538a8`).
- **Unresolved: two one-off start failures.** Twice the end-to-end program failed to start right after a fresh javac build: once with `NoClassDefFoundError` for `LoginLockout`, once with "Package kg.ecla.techmarket.controller not found in module". Both times the class files were present, and a second run without any change passed. The cause was not confirmed; one suspect is OneDrive syncing the freshly compiled files.

**Verification (final code, commit `5a538a8`)**
- `mvn test`: 79 tests in 13 test classes, 0 failures.
- `scripts/build.ps1` (javac): build OK.
- An end-to-end program started the real application windows on a temporary database and drove them through JavaFX calls (`fire()`, `setText()`). It is a temporary helper and not part of the repository.
- Result: **29 checks passed, 0 failed**, no errors on stderr. The checks:
  - registration leads to login;
  - the empty-table message, and the count shows 0;
  - the product dialog: owned by the main window, correct title, Save button fully visible after errors, an empty save keeps it open, and the name, category and price errors are shown;
  - the category dialog sits on top of the product dialog, and the new category is selected;
  - product added, success message;
  - three products sorted by name, and the filter lists the new categories;
  - case-insensitive search, the category filter, and clearing the filters;
  - the edit dialog title and prefilled form, and the edited product shows "Out of stock";
  - the delete confirmation: Cancel is the default button, Cancel keeps the product, and the product can then be deleted;
  - the Dashboard shows 2 products and low stock = 1;
  - data is kept after navigating away and back;
  - logout returns to login.
- Screenshots were reviewed: the empty Products page, the product form with error messages, the category dialog, the product list and the delete confirmation.
- Each Stage 3 commit was checked to compile on its own.

**Not verified:** use with a real mouse and keyboard (the end-to-end run used synthetic JavaFX events), other display scaling settings, and other computers.

**Correction (added in Stage 4):** double-click, Enter and the Delete key on the Products table, listed above, were not covered by any test or end-to-end check in Stage 3. They are tested since Stage 4 (`RowActionsTest`).

**Note on the session (added in Stage 5):** at 00:36, while this log was being written, the conversation reached the model's context limit for the first time, and Claude Code replaced the earlier part with a summary. The Stage 4 note mentions only the second time.

**Student's response:** sent Prompt 4 without commenting on Stage 3.

---

## Stage 4 — Categories module (part of brief Phase 5)

**Prompt 4** (Claude Opus 5.5; in Russian; 2026-12-25 00:51). Its requirements:
- Before starting: study the architecture and the Products module, check `git status` and the recent commits, don't rewrite working code without need, keep Controller → Service → DAO → Database, and run every SQL statement, fixed ones included, through PreparedStatement with try-with-resources.
- A Categories module:
  - a TableView of all categories; add, edit, and delete with a confirmation;
  - case-insensitive search by name, Cyrillic included;
  - the number of products in each category;
  - validation of the name and description, and no duplicate names;
  - no deleting a category that still has products, with a clear message to the user;
  - the list refreshes after every change, and the Categories sidebar item opens the real page.
- Extend the existing `CategoryDao` and `CategoryService`; no duplicate classes or functions; the category filter on the Products page must keep working; no non-working buttons or stubs.
- Automated tests for the DAO, the service and the UI; check the foreign-key constraints.
- Update AI_LOG.md in English. Quote: "Do not create fake Git commits and do not change commit dates."
- Afterwards: run the full test suite, fix all errors, build with `scripts/build.ps1`, check the UI, list the changed files, give step-by-step manual test instructions, and say what was verified automatically and what was not.

**What the assistant did**
- **Before writing code:** `git status` was clean on `main`, with 11 commits. The assistant re-read the Products module and the existing category code (`CategoryDao`, `CategoryService` and the "New category" dialog).
- **Shared code instead of copies** (commit `2a8f099`):
  - The Edit/Delete buttons, double-click and the Enter/Delete keys of the Products table moved into `util/RowActions`. Both tables use it.
  - The escaped LIKE pattern for name search moved from `ProductDao` into `dao/LikePatterns`. Both DAOs use it.
  - In the tests, the helpers that find a row's button and send a key press moved into `FxTestSupport`, because three test classes need them.
- **Data layer** (commit `7abdf82`):
  - `CategorySummary` (new model): a category and its number of products, one row of the Categories table.
  - `CategoryDao`:
    - `search`: a LEFT JOIN with products and `COUNT`, so empty categories show 0; case-insensitive in any alphabet through `unicode_lower`; LIKE wildcards in the input are escaped;
    - `findById`, `countProducts`, `update` and `delete`;
    - all with PreparedStatement and try-with-resources.
  - `CategoryService`:
    - `update` has the same validation as `create`; both go through one private `save` method;
    - `search`, `checkCanDelete` and `delete`;
    - a category that still has products is refused with a message that names it and its number of products, for example: "\"Laptops\" cannot be deleted because it contains 2 products. Move them to another category or delete them first.";
    - the foreign key (`ON DELETE RESTRICT`) stays as a safety net. If it blocks a delete that the service's own check let through, the user gets the same message.
- **UI** (commit `36bc3b5`):
  - The Categories page:
    - a sortable table: Category, Description, Products, and Edit/Delete buttons;
    - live search, "Clear search", the number of categories, and empty-table messages;
    - a description is shown on one line with the full text in a tooltip; an empty description is a muted dash, and a count of 0 is muted.
  - Delete first asks the service whether the category can be deleted. A category with products gets the explanation straight away, without an "Are you sure?" first. An empty category gets the usual confirmation, with Cancel as the default button.
  - The category dialog has an edit mode ("Edit category", with the fields filled in). The product form still uses the dialog to create categories.
  - `MainController`: the Categories menu item opens the real page.
- **Decisions:**
  - `create(name, description)` kept its signature, because the product form and several existing tests call it.
  - No schema change was needed: the foreign key and an index on `products.category_id` already existed.
  - Every navigation loads a page again, so the Products category filter shows renamed, added and deleted categories without extra code. A test checks this.
- **Tests:** 34 new tests, 113 in total:
  - `CategoryDaoTest` +6: product counts, Cyrillic and wildcard search, renames against the UNIQUE constraint, delete, and the foreign key in both directions (deleting a used category; moving a product to a missing one);
  - `CategoryServiceTest` +9: update rules, the messages for 1 and 2 products, missing categories, and the foreign-key safety net (tested with a DAO that misses the product on its first count);
  - `CategoryFormDialogTest` +2 (edit mode); `CategoriesScreenTest` 14 (the real page with fake dialogs, including the Products filter after category changes); `RowActionsTest` 3;
  - one test moved from `ProductDaoTest` to the new `LikePatternsTest`; `ScreensSmokeTest` now also opens Categories.

**Problems found and fixed**
- **An earlier claim that had not been tested.** The Stage 3 report and this log said that double-click or Enter edits a product and the Delete key deletes it, but no test covered that. `RowActionsTest` now does, and it passes. The behaviour worked, but the earlier statement was made without checking it.
- **A test that did not test what it claimed.** A first version of one UI test was meant to check that the muted style does not stay on a table cell after the cell shows another row. To check the test itself, the assistant temporarily removed the line in the code that clears the style. The test still passed, because after a search the table builds new cells instead of reusing them. The test now sorts the table instead, which does reuse cells. With the line removed, the new test fails for both the description and the count cell; with the real code it passes.
- Apart from these, the new tests passed on their first run, and no application code had to be fixed.
- **Note on the session:** at 01:02 the conversation reached the model's context limit, and Claude Code replaced the earlier part with a summary. The assistant continued from the summary and re-read the files before changing them.

**Verification (final code, commit `36bc3b5`)**
- `mvn test`: 113 tests in 16 test classes, 0 failures. Each Stage 4 commit was tested in exactly the state in which it was committed (82, 97 and 113 tests).
- `scripts/build.ps1` (javac): build OK.
- The end-to-end program from Stage 3 got a Categories part. It ran the real application windows on a temporary database with synthetic JavaFX events. Result: **56 checks passed, 0 failed** (the 29 Stage 3 checks and 27 new ones), no errors on stderr. It started on the first attempt this time. The new checks:
  - the Categories page lists the categories with their product counts (2 and 0, because the iPhone was deleted earlier in the run);
  - the add dialog: empty-name error, duplicate name in another case, the dialog stays open, a Cyrillic name with a two-line description is saved, sorted, selected and confirmed;
  - search with "НАУШ" finds "Наушники", the no-match message, and "Clear search";
  - the edit dialog has the right title and prefilled name; the rename is saved and confirmed;
  - deleting a category with 2 products shows an error that names the category and the count; no confirmation opens and nothing is deleted;
  - the Delete key on an empty category opens a confirmation with Cancel as the default; the category is then deleted and the deletion is confirmed;
  - back on Products, the filter lists exactly the current categories, the products show the renamed category, and filtering by the renamed and by the new empty category works.
- Screenshots were reviewed: the Categories list, the edit dialog, the in-use error, the delete confirmation, and the Products page after the changes.

**Not verified:**
- Use with a real mouse and keyboard; the Delete key in the end-to-end run was a synthetic key event.
- The description tooltip on screen (the tests check its text only).
- Two copies of the app using one database at the same time. The foreign key would still block the delete; the message for that case is tested with a simulated DAO, not with two running apps.
- Other display scaling settings and other computers.

**Student's response:** pushed `main` to a new GitHub remote at 01:26 and sent Prompt 5 at 01:31, without commenting on Stage 4 or on the open questions.

---

## Stage 5 — Customers module (part of brief Phase 5)

**Prompt 5** (Claude Opus 5.5; in Russian; 2026-12-25 01:31). Its requirements:
- Before starting: study the architecture, the Products and Categories modules, the database, DAO, service, controller, FXML and CSS code and the tests; don't rewrite working code; no duplicate classes; keep the existing interface style and architecture.
- A Customers module:
  - a TableView; add, edit, and delete with a confirmation;
  - search by name and by the other fields that are safe to search;
  - validation of every field with clear messages;
  - the table refreshes after every change;
  - database errors are handled without crashing the app.
- Security:
  - the customer's phone and address are stored in SQLite only encrypted with AES-GCM;
  - use the existing session key; the key is never saved to disk;
  - encryption and decryption happen in the DAO or the service layer;
  - the interface must never show encrypted data instead of the real values;
  - all SQL through PreparedStatement and try-with-resources;
  - no personal data or keys in logs.
- Tests: CRUD, validation, search, encryption and decryption, that the phone and address are not stored as plain text in SQLite, errors and edge cases, the FXML and the menu.
- Afterwards: run all tests, fix errors, build the app, check it on a temporary test database without touching the student's real database, and update this log with the real work, the decisions, the AI's errors and the verification. Quotes: "Не создавай фиктивные коммиты" ("Do not create fake commits") and "Не делай git commit и git push без моего разрешения" ("Do not git commit or git push without my permission").
- The report: changed files, test results, run commands, remaining problems, and an explanation of the important parts so that the student can defend the project.

**Commits:** none during the stage. As the prompt requires, the Stage 5 changes were left uncommitted, and the assistant asked the student for permission at the end of the stage. After Prompt 8 they were committed exactly as tested at the end of the stage, as `d047c1d`, and pushed to GitHub with Stage 6 on 2026-12-25 at 19:44 (see Stage 6).

**What the assistant did**
- **Before writing code:**
  - `git status` was clean, apart from one untracked file the assistant did not create (`t --count HEAD`, saved `git log` output from 01:29). The assistant left it alone.
  - `main` was in sync with `origin/main`.
  - The assistant re-read the code the module builds on: the `customers` table from Stage 2 (with the columns `phone_enc` and `address_enc`), `Crypto`, `Session`, `AuthService`, and the Categories module as the pattern to follow.
- **A shared table cell instead of a copy:** the Categories page had a private cell for optional text (one line, full text in a tooltip, a muted dash when empty). Customers needs it for the email, phone and address, so it moved into `util/TableCells`, and both pages use it. The muted text for a missing value can depend on the row: a dash if nothing was entered, "Unavailable" if the value cannot be decrypted (see Decisions). The 14 Categories page tests passed after the move.
- **Data layer:**
  - `Customer` (id, name, phone, email, address, creation date, and a flag `sensitiveDataUnavailable`) and `CustomerInput` (the four form fields as typed). The `toString()` of both leaves out the personal data, for example `Customer[id=3]`, so a customer that ends up in a log or an error message does not reveal it.
  - `CustomerDao`:
    - encrypts the phone and address with `Crypto` before every INSERT and UPDATE, and decrypts them when it reads rows. Each value gets a new random 12-byte IV and a 128-bit authentication tag; the column holds Base64(IV + ciphertext + tag);
    - gets the key from `Session` (through a supplier) on every call, so it always uses the key of the user who is signed in and never keeps its own copy. With nobody signed in it refuses to read or write instead of storing anything unencrypted;
    - search: case-insensitive in any alphabet, on the name and email only, with LIKE wildcards in the input escaped;
    - `findById`, `countOrders`, `insert`, `update` (keeps the creation date) and `delete`;
    - all SQL through PreparedStatement and try-with-resources.
  - `CustomerService` checks every field and gives each its own message. No message repeats what was typed, so a message cannot carry personal data.
    - name: required, 2 to 100 characters;
    - phone: required; only digits, spaces, brackets, hyphens and a leading +; 7 to 15 digits;
    - email: optional; in the form name@domain.tld; at most 100 characters;
    - address: optional; at most 200 characters.
  - A customer with orders cannot be deleted. The message names the customer and the number of orders, for example: "\"Айгуль Бекова\" cannot be deleted because this customer has 1 order. Customers with orders are kept for the sales history." As in Categories, the foreign key (`ON DELETE RESTRICT`) stays as a safety net and gives the same message.
  - `AppContext` creates the customer service with `Session::encryptionKey` as its key source.
- **UI:**
  - The Customers page:
    - a sortable table: Customer, Phone, Email, Address, and Edit/Delete buttons;
    - live search by name or email, "Clear search", the number of customers, and empty-table messages;
    - if the database cannot be read, the table is emptied and shows the error message instead of the old rows.
  - The Add/Edit customer dialog: a message under each invalid field; it stays open until the input is valid; a note says that the phone and address are stored encrypted.
  - Delete: a customer with orders gets the explanation straight away; any other customer gets the usual confirmation, with Cancel as the default button.
  - `MainController`: the Customers menu item opens the real page. `app.css`: a new amber `.warning-label` style for the notice described below.
- **Decisions:**
  - **Search by name and email only.** The phone and address are stored encrypted with a random IV, so SQL cannot compare them. Searching them would mean decrypting every customer on every keystroke and holding all their personal data in memory. The prompt asked for search by name "and the other fields that are safe to search"; the email is stored as plain text in the Stage 2 schema, because the prompt and the brief name only the phone and address for encryption. Tests check that a phone number or an address finds nothing.
  - **Encryption in the DAO.** The service, the UI and everything above the DAO only see plain values; no other code handles ciphertext.
  - **A value that cannot be decrypted is never shown.** AES-GCM decryption fails if the key is wrong or the stored value was changed. The DAO then returns that customer with the phone and address empty and the flag set. The table shows a muted "Unavailable", a notice above the table explains why, and the edit form asks for the values again. The other customers are shown normally.
- **Tests:** 49 new tests, 162 in total:
  - `CustomerDaoTest` 13:
    - adding, reading, updating and deleting;
    - the stored columns are AES-GCM ciphertext of the expected length and decrypt to the input;
    - the raw bytes of the database file contain the names and emails (as a control), but not the phones or addresses;
    - equal values give different ciphertext; empty values stay NULL;
    - search by name and email in any case, but not by phone or address;
    - the creation date survives an update;
    - the foreign key protects a customer with orders and rejects an order for a missing customer;
    - values encrypted with another key, or changed in the file, are marked unavailable and not shown;
    - without a signed-in user nothing is read or written;
    - `toString()` hides the personal data.
  - `CustomerServiceTest` 15:
    - every validation rule and message;
    - all invalid fields are reported at once, and nothing is saved;
    - messages and `toString()` never contain the typed personal data;
    - the update rules, and customers deleted in the meantime;
    - the delete messages for 1 and 2 orders, and the foreign-key safety net.
  - `CustomerSecurityTest` 4, with the real registration and login:
    - neither the personal data nor the session key (raw or Base64) is in the database file;
    - after logging in again, the same account reads its data again: the key is derived again from the password, not stored;
    - after logout, customer data can be neither read nor written;
    - another account sees the names, but neither the plain text nor the ciphertext of phones and addresses.
  - `CustomerFormDialogTest` 4 and `CustomersScreenTest` 13 drive the real dialog and page:
    - the table shows the decrypted values and none of the stored ciphertext;
    - search; add, edit, cancel; delete with confirmation; a customer with orders; a customer deleted elsewhere; the row buttons and keys; the empty table;
    - values that cannot be decrypted;
    - a missing `customers` table: an error message instead of a crash;
    - the session ending while the page is open: the rows are removed from the screen.
  - `ScreensSmokeTest` now also logs in, opens Customers from the menu, checks a decrypted phone, and checks that the Dashboard counts the customer.

**AI errors and problems found**
- **A design flaw from Stage 2 (the assistant's error).**
  - In Stage 2 the assistant made the AES key depend on each user's own password, and the login screen lets anyone create more accounts ("Create one").
  - So phones and addresses saved by one account cannot be decrypted by another account.
  - The assistant did not notice this in Stage 2; it showed up when the encryption was used for the first time.
  - The prompt asked to use the existing session key mechanism, so it was kept. The app now handles the case safely: "Unavailable", never ciphertext. The end-to-end run shows it with a second account.
  - Two ways to fix it are listed under Open items. The choice is the student's.
- **A test that assumed an order.** A first version of a service test expected the invalid fields in a fixed order, but `ValidationException` keeps its messages in a map with no defined order. The assistant noticed this while reviewing the test, before its first run. The test now compares sets.
- **Checking the tests themselves (mutation checks).**
  - Ten times, the assistant broke one thing in the code on purpose, ran the tests that should notice, and put the file back. Each restored file was compared byte by byte with its backup.
  - The breaks:
    - in the DAO: no encryption on write; a zero-filled key when nobody is signed in; the ciphertext returned when decryption fails (checked twice: against the data-layer tests, and against the page and dialog tests);
    - on the page: "Unavailable" replaced by a dash; the old rows kept after a failed reload; no notice; no order check before the confirmation;
    - the menu item not connected; the edit form without the phone.
  - Every break made at least one test fail.
  - One test turned out to be weaker than it looked. The test for a value changed in the file did not check that the phone and address come back empty, so on its own it would have accepted the ciphertext. It now checks that.
- **A mistake in the assistant's own checking script.** In the first run of the last check above, the two test classes were passed to Maven joined with `+`; Maven expects a comma. So no test ran, and the run reported success. The assistant noticed that no test results were reported and ran it again with a comma; both test classes then failed, as they should.
- **The IDE compiles the project too.**
  - During the mutation checks Maven reported "Nothing to compile" although source files had changed. The timestamps showed why: another program compiles the same sources into `target/classes` within a second of every change, even when Maven is not running. This is almost certainly the Java extension of VS Code, which was running. So Maven sometimes ran classes compiled by the IDE.
  - `mvn clean` in the project folder failed twice, because the empty folder `target/test-classes/META-INF` was locked by another program. Which program was not confirmed: VS Code and OneDrive are the suspects. The assistant did not force the deletion.
  - For a clean result, the final test run was repeated in a copy of the sources outside the project (see Verification).
- **Note on the session:** at 01:46 the conversation reached the context limit for the third time and was replaced with a summary. The assistant re-read the files before changing them.

**Verification**
- `mvn test` in the project folder: 162 tests in 21 test classes, 0 failures.
- The same sources (`pom.xml`, `src`, `lib`) were copied to a scratch folder outside the project and OneDrive, and `mvn test` ran there from nothing: javac compiled 63 main and 22 test files with no warnings, and all 162 tests passed.
- `scripts/build.ps1` (javac): build OK.
- The end-to-end program got a Customers part. It ran the real application windows on a temporary database with synthetic JavaFX events. Result: **104 checks passed, 0 failed** (48 new), nothing on stderr. The new checks:
  - the empty page;
  - the add dialog: the required-field errors, a phone with too few digits, a malformed email, the Save button still visible;
  - a customer with a Cyrillic name and address is saved, sorted and confirmed; the table shows the decrypted phone and address; an empty email is a dash;
  - the raw bytes of the temporary database file contain the customer names, but none of the three phones, the two addresses, or the session key (raw or Base64);
  - search by a Cyrillic name in another case and by email; no result for a phone number; "Clear search";
  - the edit dialog shows the decrypted phone and address; the change is saved and shown;
  - a customer with an order gets the explanation and no confirmation. The order was inserted directly into the temporary database, because the Orders module does not exist yet;
  - delete: Cancel is the default; cancel, then delete;
  - the Dashboard shows 2 customers;
  - logout returns to login; afterwards the session has no key, and the old key array is all zeros;
  - a second account, created with "Create one", sees the names and emails, "Unavailable" for every phone and address, and the notice.
- The end-to-end program's output and error logs contain none of the phones or addresses used.
- The student's real database was not touched: its modification time was the same before and after the end-to-end run.
- Screenshots were reviewed: the customer form with errors, the customer list, the edit dialog, the message for a customer with an order, the delete confirmation, and the page as the second account sees it.

**Not verified:**
- Use with a real mouse and keyboard.
- Two copies of the app using one database at the same time.
- Speed with many customers: every search decrypts the phone and address of each customer it returns.
- That no personal data reaches a log in general: the application has no logging at all, and the log check above covers only the end-to-end run.
- Other display scaling settings and other computers.

**Student's response:** Prompt 6 (18:45 the same day) chose fix (b) from the Open items: one administrator account. The question about commits was not answered, so the Stage 5 changes stayed uncommitted.

---

## Stage 6 — One administrator account (follow-up to Stage 5)

**Prompt 6** (Claude Opus 5.5; in Russian; 2026-12-25 18:45). The student chose the architecture: the application is for exactly one user, the administrator, and registration must be limited to one account safely. Its requirements:
- First study `Database` and the SQLite schema, `UserDao`, `AuthService`, the login and registration controllers and their FXML, `AppContext` and the existing authentication tests. Do not rewrite the working authentication without need.
- Registration:
  - allowed only while the database has no users; after the first account, no new accounts at all;
  - the "Create one" link disappears from the login screen once the account exists;
  - no way to register through a direct call of the controller or of `AuthService` either;
  - the check is made in the interface, in `AuthService` and in SQLite;
  - a refused registration shows "An administrator account already exists. Registration is disabled.";
  - no automatic creation of a second user.
- The database: protection against two windows of the app registering at the same time, with a transaction and a reliable check; a constraint inside SQLite, for example a trigger that refuses an INSERT into `users` once a row exists; a check that direct SQL cannot get around it; all SQL through PreparedStatement and try-with-resources.
- Existing data: do not delete accounts; do not delete or change customers, products or orders; do not run a migration on the real database without need. If a database already has several users, do not delete them: report it and propose a safe way to fix it.
- Eight tests: the first registration succeeds; a second registration through `AuthService` is refused; registration through the controller is unavailable once the account exists; a direct INSERT of a second user is refused by SQLite; two registrations at the same moment cannot create two users; registration stays closed after a restart; the existing administrator can still sign in; logging out does not reopen registration.
- Verification: the full Maven test suite, fix all errors, build with `scripts/build.ps1`, a first run and a second run on a separate temporary database, the student's real database untouched, and this log updated.
- Git: no commit and no push without permission; do not add the file `t --count HEAD`; no fake commits.

**Prompt 7** (in Russian; 2026-12-25 19:10; sent while the mutation checks below were running). Finish the remaining checks:
- the 11 mutation checks, each detected, each file restored byte for byte;
- a clean Maven build in a separate temporary copy; `scripts/build.ps1`;
- end to end: the first run and registration, a second start, no second registration, the administrator signs in, logout and sign-in again, old accounts and data kept;
- Customers together with Stage 6: phone and address still stored encrypted and decrypted after a restart; Products, Categories and the Dashboard still work;
- security: no second account through the interface, the service, the DAO or direct SQL; registrations at the same moment; old accounts not deleted automatically; no keys or passwords in logs; the real database not changed by the tests;
- update this log. Quote: "Не выдумывай проверки и результаты" ("Do not make up checks or results");
- Git: show `git status`; no commit or push; do not delete or overwrite the Stage 5 changes; do not add `t --count HEAD`. Do not start Orders or Reports.

**Commits:** none during the stage. After Prompt 8: Stage 5 as `d047c1d`, then Stage 6 as `e30d6a0` ("Enforce single administrator account"). After Prompt 9 both were pushed to GitHub at 19:44 (see "Commits (Prompt 8)" and "Push (Prompt 9)" at the end of this stage).

**What the assistant did**
- **Before changing anything:** saved a snapshot of the uncommitted Stage 5 work outside the project (a `git diff` of the changed files and a copy of the 15 new files), so that Stage 5 can still be committed on its own. At the end, the Stage 5 files were compared with it (see Verification).
- **Four layers enforce one account.** Each layer was removed once on purpose to show that the tests notice (see Mutation checks).
  1. **SQLite trigger `users_single_admin`:** `BEFORE INSERT ON users WHEN EXISTS (SELECT 1 FROM users)`, then `RAISE(ABORT, 'An administrator account already exists. Registration is disabled.')`.
     - It is part of the database, so it refuses a second account from any program: a plain INSERT, `INSERT OR IGNORE`, `INSERT OR REPLACE`, `REPLACE` and `INSERT … SELECT` were all tested.
     - `Database.initSchema()` creates it with `IF NOT EXISTS`, like the tables. So an existing database gets it at its next start, and no existing row is changed.
  2. **`UserDao.insertFirstUser`:** one transaction that starts with `BEGIN IMMEDIATE`.
     - It takes SQLite's write lock first, then checks that `users` is empty, inserts the account and commits.
     - A second copy of the app registering at the same moment waits for the lock, then finds the account and is refused with `RegistrationClosedException`.
     - Any error rolls the transaction back. BEGIN, COMMIT and ROLLBACK also go through PreparedStatement.
  3. **`AuthService.register`:**
     - It checks for an existing account first, before it validates the input and before it computes the PBKDF2 hash.
     - It turns the DAO's refusal into the same message.
     - It wipes the password arrays in every case.
  4. **The interface:**
     - The login screen shows "Create one" only while no account exists. Afterwards the link is hidden and takes no space.
     - `Navigator.showRegister()` refuses once an account exists, whatever calls it: it shows the login screen with the message.
     - `RegisterController` closes the form if the screen is loaded while an account exists, or when the service refuses, for example because another window was faster. The message is shown, the fields and the button are disabled, and "Back to sign in" appears.
- **Code that only served several accounts was removed:** `UserDao.insert`, `UserDao.usernameExists`, `DuplicateUsernameException`, and the "username taken" check in `AuthService`.
- **A database with several accounts from an earlier version** keeps them all:
  - every account can still sign in, and registration stays closed;
  - the login screen shows an amber warning: "This database has N accounts from an earlier version of TechMarket. They were kept and can still sign in, but no new accounts can be created: TechMarket now has one administrator account."
- **One Stage 5 test had to change.** The fourth test in `CustomerSecurityTest` created a second account through registration, which is now impossible.
  - It now creates that account the way an earlier version could have. A test helper, `OldDatabases`, removes the trigger, inserts the account with a PreparedStatement, and runs the normal start-up step, which creates the trigger again.
  - Its checks are unchanged: an older second account sees the customer names, but neither the plain text nor the ciphertext of phones and addresses.
  - Three lines of the file changed.

**Decisions**
- **One administrator account, as the student chose**, instead of envelope encryption (fix (a) in the Stage 5 Open items).
- **The "closed" check comes first.** After the first account exists, any input, valid or not, gets "Registration is disabled", and no password hash is computed for nothing.
- **`BEGIN IMMEDIATE`, not `BEGIN`.** With a plain `BEGIN`, two registrations at the same moment both read the empty table, then both need the write lock. SQLite answers one of them with `SQLITE_BUSY` ("database is locked"), so that user sees an error instead of the message (mutation D below).
- **Registration opens again only if the `users` table is empty**, and the app never deletes accounts.
- **Limit of the trigger:** anyone who can write to the database file can remove the trigger with an SQLite tool. The app creates it again at its next start. Protecting the file itself is the job of the operating-system account.
- **The student's real database:** the assistant did not open it, so it is not known whether it has several accounts.
  - At its next start with this version, the app adds the trigger to it. This changes no row: this was checked on a copy of a database made by the Stage 5 version (see Verification).
  - If the real database has several accounts, the login screen says so.
- **A safe way to fix a database with several accounts.** The prompt asked for a proposal; nothing was done automatically.
  1. Close the app and copy `~/.techmarket/techmarket.db` as a backup.
  2. Decide which account stays as the administrator.
  3. Phones and addresses can be read only by the account that saved them. For every customer the administrator sees as "Unavailable", sign in with the account that saved the customer, read the phone and address, then sign in as the administrator and enter them again in the customer's edit form.
  4. Then either keep the extra accounts (they do no harm, but the warning stays), or delete them with an SQLite tool using a parameterized `DELETE FROM users WHERE username = ?`. No other table refers to `users`, so nothing else is affected. The app itself has no function to delete accounts.

**Tests:** 183 in total. The suite had 162; one test was replaced by six, and sixteen are new.
- `UserDaoTest` (8, new):
  - the first account goes into an empty table;
  - a second one is refused, and the first row is unchanged;
  - SQLite refuses a second account sent as plain SQL in five forms (INSERT, `INSERT OR IGNORE`, `INSERT OR REPLACE`, `REPLACE`, and `INSERT … SELECT` copying the administrator's row), each with a new name and with the administrator's own name; the administrator's row stays unchanged;
  - one statement cannot insert two accounts into an empty table;
  - the trigger is created again at the next start if it was removed;
  - accounts from before the rule are kept, but no more can be added;
  - 8 threads, each with its own DAO and connections, registering at the same moment: exactly 1 account, 7 refusals;
  - 8 threads sending a plain INSERT at the same moment, with no check in Java at all: exactly 1 account, 7 refusals.
- `AuthServiceTest` (11; "username must be unique" was replaced by six tests):
  - registration is closed for any name, including the administrator's own and invalid input;
  - the password arrays are wiped even when registration is refused;
  - 8 copies of the service (like 8 app windows) registering at the same moment: exactly 1 account; the other 7 get the message;
  - after a restart (a new `Database` object and the start-up schema step) registration stays closed, and the administrator signs in;
  - logging out does not open registration;
  - accounts from before the rule are kept and can still sign in.
- `AuthScreensTest` (8, new) uses the real FXML screens on a temporary database:
  - the first run creates the administrator account; the login screen then has no "Create one";
  - once the account exists, there is no link, and it takes no space;
  - neither the hidden link, fired from code, nor `Navigator.showRegister()` opens registration;
  - the registration screen loaded directly is closed; even with its button enabled again from code, the service refuses;
  - two registration screens submitted at the same moment create one account: one goes to the login screen, the other is closed with the message;
  - logging out leads to a login screen without registration;
  - after a restart the app opens the login screen, and the administrator signs in;
  - a database with two older accounts keeps both and shows the warning.

The eight tests the prompt asked for:

| Required test | Where |
|---|---|
| First registration succeeds | `UserDaoTest.theFirstAccountIsInsertedIntoAnEmptyTable`, `AuthScreensTest.theFirstRunCreatesTheAdministratorAccount` |
| Second registration through `AuthService` refused | `AuthServiceTest.afterTheFirstAccountRegistrationIsClosedForAnyName` |
| Registration through the controller unavailable | `AuthScreensTest.theRegistrationScreenLoadedDirectlyCannotCreateAnAccount`, `AuthScreensTest.neitherTheHiddenLinkNorTheNavigatorOpenRegistration` |
| Direct INSERT of a second user refused by SQLite | `UserDaoTest.sqliteRefusesASecondAccountWhateverTheInsertLooksLike` and two more `UserDaoTest` tests |
| Two registrations at the same moment | `UserDaoTest` (2 tests, 8 threads each), `AuthServiceTest.registrationsAtTheSameMomentCreateExactlyOneAccount`, `AuthScreensTest.twoWindowsRegisteringAtOnceOnTheFirstRunCreateOneAccount` |
| Closed after a restart | `AuthServiceTest.registrationStaysClosedAfterARestart`, `AuthScreensTest.afterARestartTheAdministratorSignsInAndRegistrationStaysClosed` |
| The administrator can still sign in | the same two restart tests, and `AuthServiceTest.afterTheFirstAccountRegistrationIsClosedForAnyName` |
| Logout does not reopen registration | `AuthServiceTest.loggingOutDoesNotOpenRegistration`, `AuthScreensTest.signingOutLeadsToALoginScreenWithoutRegistration` |

**Mutation checks.** Each check removed one protection on purpose, ran the five related test classes (32 tests), put the file back and compared it byte for byte with its backup. At the end, the six files were also compared with copies taken before the first check: all identical. Every check made at least one test fail.

| | Protection removed | What failed |
|---|---|---|
| A | The trigger never fires (`WHEN 0`) | 5 `UserDaoTest` tests: every direct-SQL case; 8 plain INSERTs at the same moment created 8 accounts. No service or screen test failed because of it (only the unrelated clean-up error described below), because the transaction check still worked. |
| B | The check inside the transaction | 5 tests. The trigger still stopped every second account (`SQLITE_CONSTRAINT_TRIGGER`), but the error reached the user as a generic error instead of the message, and the two-window test timed out because the losing window was not closed. |
| C | Both the trigger and the transaction check | 9 tests: 8 threads created 8 accounts (through the DAO, plain SQL and the service), and the two-window test timed out. The service's first check alone does not stop registrations at the same moment. |
| D | `BEGIN` instead of `BEGIN IMMEDIATE` | 2 tests: in the 8-thread DAO and service tests, registrations failed with `SQLITE_BUSY` ("database is locked") instead of getting the message. |
| E | The service's first check | 1 test: after the account exists, invalid input got a validation message instead of "Registration is disabled". |
| F | The service does not turn the DAO's refusal into the message | 2 tests: the DAO's exception escaped from the 8-copy service test; the two-window test timed out. |
| G | "Create one" always visible | 5 `AuthScreensTest` tests |
| H | No guard in `Navigator.showRegister()` | 2 tests: the hidden link and the direct call opened registration. |
| I | The registration screen is not closed when loaded while an account exists | 1 test |
| J | The registration screen is not closed after a refusal | 2 tests (time-outs: the form stayed open) |
| K | No warning about several accounts | 1 test |

**AI errors and problems found**
- **An unstable test (the assistant's error).**
  - In 8 of the 11 mutation runs, `AuthScreensTest.afterARestartTheAdministratorSignsInAndRegistrationStaysClosed` also reported "Failed to close extension context". That has nothing to do with the mutations: JUnit could not delete the test's temporary folder.
  - The cause: the Dashboard, the first page after login, was still loading its data on a background thread when the test ended. It opened the database after JUnit had deleted it, and SQLite created the file again.
  - The first full test run had passed by chance.
  - The fix is in the test: after each test, it waits for the app's background threads to finish. Afterwards, the same five test classes ran five times in a row without an error, and the full suite passed (see Verification).
  - Every mutation run also had at least one real failure of its own, so the mutation results do not depend on this error.
- **Junk in the first draft of `AuthScreensTest`:** a meaningless assertion, an unused helper and import, and complicated code for the expected notice. The assistant noticed them in its own review and removed them before the first run.
- **The Stage 5 end-to-end program created a second account with "Create one"**, which is now impossible. That part was replaced (see Verification).
- **Maven ran classes compiled by the IDE again** (see Stage 5): every mutation run reported "Nothing to compile".
  - Each mutation produced exactly the failures expected for it, which shows that the changed code was the code that ran.
  - For the test fix, `javap` confirmed that the compiled test class contained the new method.
  - The definitive result is the clean copy, where javac compiled everything itself.
- **Note on the session:** at 18:59 the conversation reached the context limit for the fourth time and was replaced with a summary. The assistant re-read the files before changing them.

**Verification**
- `mvn test` in the project folder: 183 tests, 0 failures, both before the test fix and after it (the final run).
- A clean copy (`pom.xml`, `src` and `lib` copied outside the project): javac compiled 63 main and 25 test files with no warnings; 183 tests, 0 failures.
- After the test fix, the five authentication-related test classes (32 tests) ran five times in a row: all passed, with no clean-up error.
- `scripts/build.ps1`: build OK. The script deletes `out` and compiles everything.
- End-to-end runs of the real application windows with synthetic JavaFX events (no mouse). The databases were scratch files outside the project.
  1. **First run on a new temporary database: 107 checks passed, 0 failed.**
     - The registration screen has the administrator heading and no "Back to sign in". The account is created; the login screen then has no "Create one", and the database has exactly 1 account.
     - Then the whole earlier run, unchanged:
       - Products, Categories and Customers;
       - phones and addresses encrypted in the file, decrypted on the screen;
       - the Dashboard;
       - logout: no key left, and the old key array is all zeros.
     - After logout:
       - there is no "Create one";
       - the hidden link, fired from code, keeps the login screen and shows the message;
       - a direct SQL INSERT of a second account is refused by SQLite;
       - still exactly 1 account.
  2. **Second start on the same database: 20 checks passed, 0 failed.**
     - The app opens the login screen, not registration: no "Create one" and no warning.
     - A wrong password is refused as before, and the administrator signs in.
     - The Dashboard shows the saved counts: 2 products, 2 customers, 1 order, 1 low-stock item.
     - The customers' phones and addresses are decrypted with the key derived at this login, and the products are kept.
     - Logout, then sign-in again in the same run: the phone is decrypted again. After the second logout, still exactly 1 account.
     - An earlier version of this run, without the Dashboard and the second sign-in, passed its 12 checks.
  3. **Two app processes registering at the same moment** on another new database:
     - Both pressed "Create account" in the same millisecond. "admin" was created after 580 ms. "boss" was refused after 862 ms with the message, and its form was disabled with "Back to sign in".
     - The refusal came later than the hashing takes, which indicates that "boss" had passed the service's first check and was refused by the check inside the `BEGIN IMMEDIATE` transaction. This is a conclusion from the timing; the app does not record which check refused it.
     - Each process passed its 3 checks; the database had exactly 1 account.
  4. **A database made by the Stage 5 version, started with this version, on a copy: 15 checks passed, 0 failed.** The database was left by the Stage 5 end-to-end run: accounts "alan" and "clerk", customers, products, an order, no trigger.
     - The login screen shows the warning about 2 accounts and no "Create one".
     - "clerk" still signs in and sees the names, and "Unavailable" for the phones, as in Stage 5. "alan" reads the phones and addresses saved with that account, and the products are shown.
     - Afterwards: the trigger exists, a direct INSERT of a third account is refused, and no row in the 6 tables was added, removed or changed.
     - The original Stage 5 file was not modified (same time and hash).
- Logs: none of the passwords, phones or addresses used, and no exception, in:
  - the standard output and error of all six end-to-end processes;
  - the 46 Maven test report files.

  The application code writes no logs and no console output at all: no `System.out`, `System.err`, `printStackTrace` or logger.
- The student's real database was never opened. Its modification time was 2026-12-25 00:04:56 at the end of Stage 5 and at every check in Stage 6, the last one after all test and end-to-end runs.
- The Stage 5 work was compared with the snapshot taken before Stage 6. All Stage 5 files are identical, except the three lines of `CustomerSecurityTest` described above.
- Screenshots were reviewed:
  - the first-run registration screen;
  - the login screen with the message after the hidden link was fired;
  - the login screen after the restart;
  - the Customers page after the restart;
  - the refused window in the race;
  - the login screen with the several-accounts warning.

**Not verified:**
- Use with a real mouse and keyboard.
- The student's real database: it was not opened, so whether it has several accounts is unknown.
- A database on a network drive. The protection relies on SQLite's file locking, which is not reliable on network file systems. The app keeps its database in the user's home folder.
- Other display scaling settings and other computers.

**Student's response:** Prompt 8 asked for two commits, and Prompt 9 for the push (below).

**Commits (Prompt 8)**

**Prompt 8** (in Russian; 2026-12-25 19:34). Create two separate commits: first Stage 5 ("Add Customers module with encrypted contact data"), then Stage 6 ("Enforce single administrator account").
- Before starting: check `git status`, check that HEAD is `d206bad` and that `main` matches `origin/main`, and use the Stage 5 snapshot.
- Stage 5 commit: check the staged diff and run the full test suite before committing.
- Stage 6 commit: only the Stage 6 changes, with the needed change in `CustomerSecurityTest`.
- Leave out `target`, `out`, temporary files and `t --count HEAD`.
- No destructive commands such as `git reset --hard` or `git clean`. No rewritten history or changed dates, and no fake commits.
- No push without separate permission. If the two stages cannot be separated cleanly, stop and explain instead of committing.

How the commits were made:
- **Checked first:** branch `main`; HEAD `d206bad`; `origin/main` `d206bad` (the local reference, no fetch); nothing staged. A copy of the whole uncommitted state was saved outside the project.
- **Stage 5, `d047c1d` (19:37, 21 files).** It was built in the index only, so the working files were not touched:
  - the Stage 5 snapshot's patch was applied to the index (`git apply --cached`);
  - the 15 new files were taken from the snapshot (`git hash-object`, `git update-index`).

  So the commit holds Stage 5 exactly as it was tested at the end of the stage, including the Stage 5 versions of `CustomerSecurityTest` and of this log. Before the commit:
  - the staged diff contained no Stage 6 names (the trigger, `insertFirstUser`, `REGISTRATION_CLOSED` and others);
  - the staged files were exported to a folder outside the project (`git checkout-index`) and tested there: javac compiled 63 main and 22 test files with no warnings; 162 tests, 0 failures.
- **Stage 6, `e30d6a0` (19:39, 13 files): "Enforce single administrator account".** The remaining changes, staged by file name:
  - `Database`, `UserDao`, `AuthService`, `LoginController`, `RegisterController`, `Navigator` and `login.fxml`;
  - `AuthServiceTest` and `CustomerSecurityTest`;
  - the new `UserDaoTest`, `AuthScreensTest` and `OldDatabases`;
  - this log.

  It was tested the same way before the commit: javac compiled 63 main and 25 test files with no warnings; 183 tests, 0 failures. The tested files and the committed files differ only in this log, which was completed after that test run.
- **Not included:** `target/` and `out/` (ignored by `.gitignore`), the scratch files outside the project, and `t --count HEAD`.
- **No push at that point:** `origin/main` stayed at `d206bad` until the push after Prompt 9 (below).

**Push (Prompt 9)**

**Prompt 9** (in Russian; 2026-12-25 19:44). Push the two commits to GitHub, branch `main`.
- Before the push, check:
  - the branch;
  - that both commits are in the local history, in this order;
  - `git status`;
  - that `t --count HEAD` is not committed;
  - that `main` has not diverged from `origin/main`.
- Change no code, no database and no history.
- No force push and no rewritten history: if the push is rejected, stop and report.

What was done:
- **Checks before the push**, all read-only:
  - branch `main`; order `d206bad` → `d047c1d` → `e30d6a0`;
  - nothing staged or modified; `t --count HEAD` untracked and in neither commit;
  - `origin` is the student's GitHub repository;
  - `git ls-remote` showed GitHub `main` at `d206bad`, so the push was a fast-forward.
- **Push:** `git push origin main` succeeded on 2026-12-25 at 19:44 (local time): `d206bad..e30d6a0  main -> main`. It was not a force push.
- **After the push:**
  - `HEAD`, `origin/main` and GitHub `main` (checked with `git ls-remote`) all pointed to `e30d6a0`;
  - `git status` reported the branch up to date with `origin/main`, with only `t --count HEAD` untracked.
- **Prompt 10** (in Russian; 2026-12-25 19:48) asked to record the push in this file, in a separate commit, and to push that commit. That commit, `2c4584a` ("Update AI_LOG after Stage 5 and Stage 6 push"), was made at 19:51 and pushed at 19:51 as a fast-forward (`e30d6a0..2c4584a`), not a force push. At the start of Stage 7, `HEAD` and `origin/main` both pointed to `2c4584a`.

---

## Stage 7 — Orders module (part of brief Phase 5)

**Prompt 11** (Claude Opus 5.5; in English; 2026-12-25 19:55). Build the Orders module. Its requirements:
- **Before starting:** check `git status`, study the architecture and this log, and follow the existing patterns. Do not rewrite existing modules without need. Do not add or change `t --count HEAD`. No commit and no push without separate permission.
- **Orders page:**
  - a table with the order ID, customer, date, number of items, total and status;
  - search by order ID or customer name, and a status filter;
  - the table is refreshed after a new order; order details can be opened;
  - a clear empty state, loading and error handling, and the light design.
- **New-order dialog:**
  - an existing customer, and one or more products, each with a quantity;
  - the current price, the line subtotal and the order total, calculated automatically, and a summary;
  - everything validated before saving. Refused: an empty order, the same product twice, a zero or negative quantity, more than the stock, an invalid customer or product;
  - the prices are the products' prices at the moment the order is created.
- **Database:**
  - study the schema first;
  - the prompt suggested `orders` (id, customer_id, order_date, total_amount, status) and `order_items` (id, order_id, product_id, quantity, unit_price, subtotal);
  - foreign keys, PreparedStatement, try-with-resources and correct JOINs;
  - quote: "Do not duplicate existing tables or columns";
  - each line keeps the price at the time of purchase.
- **Stock (marked critical):**
  - checking and reducing the stock and saving the order and its lines happen in one transaction, rolled back completely on any failure;
  - no partial order and no partial stock change;
  - protection against race conditions: the stock is checked again inside the transaction and never goes negative.
- **Details:**
  - the order ID, the date and the status;
  - the customer's name and contact details, through the existing decryption and session mechanism;
  - the product names, quantities, unit prices, subtotals and the total, from the stored unit prices.
- **Status:**
  - at least COMPLETED and CANCELLED, following the existing convention;
  - cancelling returns the stock of every product in one transaction;
  - the stock is never returned twice, and a cancelled order cannot be cancelled again.
- **Architecture:** model, DAO, service, controller, FXML and CSS. Business logic and transactions stay out of the JavaFX controllers.
- **Security:**
  - PreparedStatement, validation in the service layer, foreign keys, safe handling of database errors;
  - no passwords or keys exposed and no customer data in logs;
  - the existing authentication, session and encryption respected.
- **Tests:**
  - DAO, service and interface tests;
  - temporary databases only.
- **Design:** no redesign of the application.
- **This log:** the implementation, the files, the schema changes, the transaction and stock logic, the tests with their real results, the bugs and fixes, and the limitations. Quote: "Do not invent test results."
- **Verification:**
  - the full Maven suite and `scripts/build.ps1`;
  - a new temporary database, then a restart on it, checking that creating and cancelling orders change the stock correctly;
  - the real database untouched;
  - `git diff` and `git status`, with no unrelated files changed.
- **Git:** no commit, push, rebase, reset or rewritten history; wait for permission. Do not start Stage 8 before the student has reviewed the report.

**Commits:** none during Stage 7. Stage 7 and the Prompt 12 fix were committed later, together, as `5b274da` (Prompt 13; see Stage 8).

**What the assistant did**
- **Studied the project first:**
  - `git status`: only `t --count HEAD` untracked; HEAD `2c4584a`, the same as `origin/main`;
  - the schema in `Database` and its history (`git log`);
  - the Products and Customers DAOs, services and controllers, `AppContext`, `MainController`, the dashboard queries and this log.
- **No schema change and no migration.** Both tables already existed, unchanged since Stage 2 (commit `7ed5075`), so every existing database has them:
  - `orders`: `customer_id` → `customers` (ON DELETE RESTRICT), `order_date`, `total` (CHECK ≥ 0), `status` (CHECK: PENDING, COMPLETED or CANCELLED; default COMPLETED);
  - `order_items`: `order_id` → `orders` (ON DELETE CASCADE), `product_id` → `products` (ON DELETE RESTRICT), `quantity` (CHECK > 0), `unit_price` (CHECK ≥ 0);
  - indexes on the customer, the date, the order and the product.

  How the prompt's suggestions map onto them:
  - The existing `total` column is used. A second `total_amount` column would duplicate it, which the prompt forbids.
  - The line subtotal is not stored. It is always quantity × unit price, and both are stored with the line and never change afterwards, so a stored copy could only disagree with them.
  - Dates stay `YYYY-MM-DD`, the format the dashboard queries already expect.
  - The statuses are the existing three. The app creates orders as COMPLETED and cancels them to CANCELLED. PENDING is only displayed: no feature creates it.
- **New files (21):**
  - models: `Order`, `OrderItem` (with `subtotal()`), `OrderDetails`, `OrderStatus`;
  - `db/Transactions` (see "Transactions and stock");
  - `dao/OrderDao`, and `dao/SqlValues` with two helpers moved out of `ProductDao` because `OrderDao` needs them too;
  - `service/OrderService`: all the rules and messages;
  - controllers: `OrdersController` (the page), `OrderFormController` with `OrderFormDialog` (the new-order window), `OrderDetailsController` with `OrderDetailsDialog` (the details window);
  - FXML: `orders.fxml`, `order-form.fxml`, `order-details.fxml`;
  - tests: `OrderDaoTest`, `OrderServiceTest`, `OrdersScreenTest`, `OrderFormDialogTest`, `OrderDetailsDialogTest`.
- **Changed files (12, with this log):**
  - `MainController`: the Orders menu item opens the new page instead of the placeholder (one entry in its list of pages);
  - `AppContext`: creates `OrderService`. It shares the `CustomerDao` of `CustomerService`, so the details read phones and addresses with the same session key;
  - `UserDao`: `insertFirstUser` now runs its transaction through `Transactions.immediate`. Its own BEGIN/COMMIT/ROLLBACK code moved there; the behaviour is the same, and the Stage 6 tests pass;
  - `ProductDao`: uses `SqlValues`; nothing else changed;
  - `FormDialog`: an overload that takes the save button, for "Create order";
  - `FieldErrors`: `clear(String)` is now public, so the order form can clear the lines' message when the lines change;
  - `Alerts`: `confirmAction`, a confirmation built like the delete confirmation (red action button; the other button is the default), for "Cancel order" / "Keep order". The delete confirmation uses the same code, unchanged in behaviour;
  - `RowActions`: `installKeys`, where the Delete key is optional. The orders table opens the details with Enter or a double-click, and the Delete key does nothing there: orders are cancelled, not deleted;
  - `TableCells`: a formatted cell and a money cell;
  - `app.css`: three rules, for the lines table, the summary box and the total;
  - `ScreensSmokeTest`: also opens the Orders page from the menu and checks that the dashboard counts the order;
  - this log.
- **The Orders page:**
  - the columns Order (#number), Customer, Date, Items (units), Total and Status (a green, red or amber badge);
  - "View" in every row, and "Cancel order" in the rows that are not cancelled;
  - search by number ("12" or "#12") or by customer name, in any case and alphabet;
  - a status filter, "Clear filters", a count, and a message under the table for no orders, no match and a database error;
  - after a new order or a cancellation, the table is read again, the order is selected, and a short message is shown.
- **The new-order window:**
  - a customer, then products added one at a time with a quantity (Enter in the quantity field adds the line);
  - the product list shows each product's current price and stock;
  - each line shows the unit price and its subtotal, with a "Remove" button; the summary shows the customer, the number of products and units, and the total;
  - every refusal is shown next to its field, and the window stays open with everything entered.
- **The details window:**
  - the number, the status badge, the date and, for a cancelled order, a notice;
  - the customer's name, phone, email and address. The phone and address are decrypted with the signed-in user's key through the existing `CustomerDao`. If they cannot be decrypted, the window shows "Unavailable" and a notice, as the Customers page does, never the ciphertext;
  - the lines with the stored unit prices and subtotals, and the stored total.
- **Every query of the module runs on the JavaFX thread**, like the other pages (local SQLite). The dashboard keeps its background loading.

**Transactions and stock**
- **`Transactions.immediate`** runs one unit of work as one SQLite transaction:
  - it starts with `BEGIN IMMEDIATE`, which takes SQLite's write lock before the first statement. Another connection that wants to write (another window or another copy of the app) waits for the lock, up to the driver's busy timeout of 3 seconds;
  - it ends with COMMIT, or ROLLBACK on any exception;
  - BEGIN, COMMIT and ROLLBACK go through PreparedStatement like all other SQL.
- **Creating an order** (`OrderDao.create`), all in one transaction:
  1. the customer must still exist;
  2. each product must still exist, still have the line's price, and have enough stock;
  3. the order row is inserted with its total, then each line with its quantity and unit price;
  4. the stock is reduced with `UPDATE products SET quantity = quantity - ? WHERE id = ? AND quantity >= ?`. If no row changed, the order is refused, so the stock cannot go negative even without step 2. The table's `CHECK (quantity >= 0)` is a third guard.

  Any refusal or error rolls back everything: no order, no line, no stock change.
- **Why the price is checked again:** a line keeps the price the user saw when adding it. If the price changed in the meantime, for example in another window, the order is refused with both prices. The window then updates its lines and its product list, so the next "Create order" uses the current price.
- **Cancelling an order** (`OrderDao.cancel`), in one transaction:
  1. `UPDATE orders SET status = 'CANCELLED' WHERE id = ? AND status <> 'CANCELLED'` (with parameters). Only one cancellation can change the row. A second one, even at the same moment from another window, changes nothing and is refused with "already cancelled", so the stock is never returned twice;
  2. each line's quantity is added back to its product, and each of these updates must change exactly one row. A product deleted outside the app (possible only with foreign keys switched off) stops the cancellation, and nothing changes.
- **The price at purchase:** `order_items.unit_price` and `orders.total` are written once and never changed; cancelling only changes the status. The page and the details read these stored values, never the product's current price.
- **The checks in `OrderService`** come before the transaction, to give each message its field:
  - a customer chosen, and at least one line;
  - a valid line: product, name and price present; a quantity from 1 to 1,000,000;
  - one line per product;
  - when a line is added: the stock as the window loaded it.

  The checks inside the transaction are the ones that protect the data.

**Tests:** 60 new, in five classes, plus one extended test. All of them use temporary databases (JUnit temporary folders).
- `OrderDaoTest` (15), on SQLite:
  - creating an order saves the order, its lines and their prices, and takes the stock;
  - the list joins the customer, counts units (not lines), filters by name (any case, Cyrillic), number and status, and treats `%` as a character;
  - an order without lines, possible in a database edited outside the app, is still listed, with 0 items;
  - the lines keep their stored price after the product's price changes;
  - not enough stock, a missing customer or product, or a changed price: refused, and every row of `orders`, `order_items` and `products` is unchanged;
  - two lines of one product cannot together take more than its stock (the stock condition of the UPDATE on its own);
  - a failure halfway (a test trigger fails the second stock update) rolls back the order, both lines and the first stock change;
  - cancelling returns the stock once and keeps the lines and the total; a second cancellation and an unknown order are refused and change nothing; a failed cancellation changes nothing; a product deleted outside the app stops the cancellation;
  - foreign keys refuse orders and lines that point nowhere, and protect customers and products that orders use;
  - SQLite itself refuses negative stock, a zero quantity, a negative price and an unknown status;
  - 8 threads, each with its own DAO and connections, cancelling the same order at the same moment: 1 cancellation, 7 refusals, the stock returned once.
- `OrderServiceTest` (23: 16 tests, and one test with 7 cases), with the real DAOs:
  - a valid order with two products: the current prices, the subtotals, the total, the date, the status and the units;
  - the stock goes down, and the last units can be sold;
  - not enough stock: refused when the line is added, and refused at saving when another window sold the stock in the meantime; nothing saved;
  - every invalid quantity when a line is added (empty, not a number, a decimal, 0, negative, over 1,000,000, more than the stock), and invalid quantities in the lines at saving;
  - an empty order, a missing customer, the same product twice, an invalid line, a customer or product deleted in another window: refused, nothing saved;
  - cancelling returns the stock and keeps the total; a second cancellation is refused and returns nothing;
  - a later price change does not change an existing order's lines or total, even after its cancellation; a new order uses the new price;
  - a price changed while the order was being made: refused with both prices;
  - 8 copies of the service (like 8 windows), each ordering 2 of 5 laptops at the same moment: exactly 2 orders, 6 refusals "Not enough stock for "Laptop": 1 available, 2 in the order.", 1 laptop left;
  - search by number ("12", "#12") or name; a number too long for an order number is searched as a name;
  - the details: the customer with the decrypted phone and address, and the stored lines;
  - without a signed-in user (after logout), the orders are still listed, but the details refuse to read the contact data.
- `OrdersScreenTest` (11), the real page on a temporary database, with the windows replaced by a test double:
  - the columns, newest first, and the badges; no "Cancel order" for a cancelled order;
  - search and status filter, "Clear filters", the count and the placeholders;
  - a new order appears in the table, selected, with the message; a closed new-order window changes nothing;
  - "Cancel order" asks first; "Keep order" changes nothing; cancelling returns the stock and updates the row;
  - the question names the order, the total and the units, and "Keep order" is the default button;
  - an order cancelled in another window: the page reports it, refreshes the row, and the stock is not returned twice;
  - "View" shows the order read again from the database; an order that no longer exists is reported and leaves the table;
  - an empty database shows a helpful placeholder; a database error is shown without breaking the page.
- `OrderFormDialogTest` (6), the real new-order window:
  - lines with prices, subtotals and the total, "Remove", the summary, then "Create order";
  - every rule explained next to its field, and nothing saved;
  - Enter in the quantity field adds the line and does not create the order;
  - stock and price changes from another window: the refusal is shown, the window shows the current values, and the next "Create order" uses them;
  - a database error keeps the window open with everything entered, and the order row was rolled back;
  - without customers or products, the lists say where to add them.
- `OrderDetailsDialogTest` (5), the real details window: all the fields; the stored prices, not the current ones; the cancelled notice; muted dashes for missing contact data; "Unavailable" and no ciphertext when the contact data cannot be decrypted.
- `ScreensSmokeTest` (extended): the Orders menu item opens the real Orders page, which lists an order, and the dashboard then counts 1 order.

The tests the prompt asked for:

| Required test | Where |
|---|---|
| DAO: create order | `OrderDaoTest.createSavesTheOrderAndItsLinesWithTheirPricesAndTakesTheStock` |
| DAO: retrieve orders, details and items; JOINs with customers and products | `OrderDaoTest.searchJoinsTheCustomerCountsUnitsAndFiltersByNameNumberAndStatus`, `anOrderWithoutLinesStillAppearsWithZeroItems`, `theLinesKeepTheirStoredPriceWhenTheProductChanges` |
| DAO: invalid foreign keys | `OrderDaoTest.foreignKeysRefuseRowsThatPointNowhereAndProtectWhatOrdersUse`, `aMissingCustomerOrProductSavesNothing` |
| DAO: transaction rollback | `OrderDaoTest.aFailureHalfwayThroughRollsBackTheWholeOrder`, `aFailedCancellationChangesNothing`, and the refusal tests, which compare every row before and after |
| Valid order; multiple products; correct total | `OrderServiceTest.aValidOrderWithSeveralProductsIsSavedWithTheCorrectTotal` |
| Insufficient stock | `OrderServiceTest.notEnoughStockIsRefusedAndNothingChanges` |
| Invalid quantity | `OrderServiceTest.invalidQuantitiesAreRefusedWhenALineIsAdded` (7 cases), `invalidQuantitiesAreRefusedWhenTheOrderIsSaved` |
| Empty order | `OrderServiceTest.anEmptyOrderIsRefused` |
| Duplicate products | `OrderServiceTest.duplicateProductsAreRefused` |
| Invalid customer | `OrderServiceTest.anInvalidCustomerIsRefused` (and `anInvalidProductIsRefused`) |
| Stock reduction | `OrderServiceTest.theOrderedQuantitiesAreTakenOutOfStock` |
| Cancellation restores stock | `OrderServiceTest.cancellingAnOrderReturnsItsProductsToStock` |
| Repeated cancellation does not restore twice | `OrderServiceTest.cancellingTwiceDoesNotReturnTheStockTwice`, `OrderDaoTest.cancellationsAtTheSameMomentReturnTheStockOnce` |
| Price changes do not change old totals | `OrderServiceTest.laterPriceChangesDoNotChangeExistingOrders` |
| Concurrent stock-purchase protection | `OrderServiceTest.ordersAtTheSameMomentNeverSellMoreThanTheStock` |
| UI: the Orders screen loads | `OrdersScreenTest` (11 tests), `ScreensSmokeTest` |
| UI: the create dialog works | `OrderFormDialogTest.buildsTheOrderWithPricesSubtotalsAndTotalThenCreatesIt` |
| UI: validation messages display | `OrderFormDialogTest.everyRuleIsExplainedNextToItsFieldAndNothingIsSaved`, `stockAndPriceChangesFromAnotherWindowAreShownAndTheOrderUsesTheCurrentValues` |
| UI: the table refreshes after creation | `OrdersScreenTest.aNewOrderAppearsSelectedWithAConfirmation` |
| UI: details display correctly | `OrderDetailsDialogTest` (5 tests), `OrdersScreenTest.viewShowsTheOrderWithItsLinesAndTheCustomer` |

**Mutation checks.** Each check removed one protection on purpose in a scratch copy of the project, never in the project itself. It then ran 8 test classes (80 tests): the five Orders classes, `ScreensSmokeTest`, and `UserDaoTest` and `AuthServiceTest`, because `UserDao` now uses `Transactions` too. Then it put the file back and compared it byte for byte with the project. Maven compiled the 76 main and 30 test files itself in every run. Without a mutation, all 80 tests passed. Every check made at least one test fail, except M02, as expected.

| | Protection removed | What failed |
|---|---|---|
| M01 | `BEGIN` instead of `BEGIN IMMEDIATE` | 1 failure and 1 error. Of 8 orders placed at the same moment, 1 was created and 7 failed with a database error ("Cannot create order"), instead of 2 created and 6 refused with the message. In the Stage 6 test of 8 registrations at the same moment, a registration failed with a database error ("Cannot create user") instead of the refusal. The stock was not oversold, but orders that could have been made failed. |
| M02 | The stock check before the stock UPDATE | Nothing, as expected. The stock condition of the UPDATE refuses the same orders, with the same messages in every test, and the rollback removes the order row already written. The check only refuses earlier, before anything is written. |
| M03 | The stock condition of the UPDATE (`AND quantity >= ?`) | 1: `OrderDaoTest.twoLinesOfOneProductCannotTogetherTakeMoreThanItsStock`. SQLite's CHECK stopped the negative stock, but as a database error (`ConstraintViolationException`) instead of the refusal. |
| M04 | Both stock checks | 5: in the DAO (2), the service (2, one of them the 8 orders at the same moment) and the new-order window (1). Only `CHECK (quantity >= 0)` was left: the stock still never went negative, but the user got a database error instead of the message. |
| M05 | The status condition of the cancellation (`AND status <> ?`) | 4: a second cancellation was not refused; 8 cancellations at the same moment all succeeded instead of 1; the page did not report an order cancelled in another window. |
| M06 | `COMMIT` instead of `ROLLBACK` after an error | 5: the four `OrderDaoTest` tests where the error comes after a write (the failure halfway, the failed cancellation, the cancellation of an order whose product was deleted, the two lines of one product), and the new-order window's database-error test: the partial changes were kept. The other refusal tests passed, because their checks refuse before anything is written. |
| M07 | The price check | 3 (DAO, service, new-order window): an order whose price had changed was saved instead of refused. |
| M08 | The lines read with the product's current price (`p.price`) instead of the stored one | 3: the DAO, the service and the details window showed the new price in an old order. |
| M09 | The customer check inside the transaction | 2: an order for a deleted customer was stopped only by the foreign key, as a database error instead of the message. |
| M10 | The cancellation skips a line whose product is missing | 1: `OrderDaoTest.cancellingAnOrderWhoseProductWasDeletedOutsideTheAppChangesNothing` |
| M11 | The search ignores the status filter | 4 (DAO, service, page): orders of every status were listed. |
| M12 | The service accepts the same product twice | 1: `OrderServiceTest.duplicateProductsAreRefused` |
| M13 | The stock check when a line is added | 3: a line for more than the stock was accepted by the service (2 tests), and the new-order window showed no "Only 5 in stock". |
| M14 | The page is not read again after a new order | 1: `OrdersScreenTest.aNewOrderAppearsSelectedWithAConfirmation` (3 orders listed instead of 4) |
| M15 | "Cancel order" also shown for cancelled orders | 2 `OrdersScreenTest` tests |
| M16 | The new-order window does not read the products again after a refusal | 1: `OrderFormDialogTest.stockAndPriceChangesFromAnotherWindowAreShownAndTheOrderUsesTheCurrentValues` (the product list kept the old stock) |

The checks were run three times, because of errors in the assistant's script (see "AI errors"). The table shows only results from copies that the script had not spoiled: M01 to M03 from the first run; M04, M05, M07 to M11, M14 and M16 from the second; M06, M12, M13 and M15 from the third. The first two runs (2026-12-25) used a copy made before the Orders page header was fixed; the fix changed only `orders.fxml`, which no check touches. The third run (2026-12-26) used a fresh copy of the final code. At the end of the second and the third run, all 122 files under `src` and `pom.xml` in the copy were identical to the project.

**AI errors and problems found**
- **Wrong stock numbers in the first draft of `OrdersScreenTest`.** The draft forgot that cancelling the first test order returns a laptop to stock, so three expected numbers were wrong. Found in the assistant's own review, fixed before the first run.
- **Junk in the first drafts of the tests**, found in the same review and removed before the first run:
  - `OrderFormDialogTest`: a complicated type check of a button, a meaningless `assertEquals("", ... ? "" : "")`, and an unused import;
  - `OrderDaoTest`: a nonsensical text prefix (`sql.substring(14, 25)`) in a helper's output;
  - `OrdersScreenTest`: a pointless last assertion;
  - `OrderService`: a needless BigDecimal comparison, simplified.
- **A missing test.** While planning the mutation checks, the assistant noticed that no test covered the stock condition of the stock UPDATE on its own: every test that sold too much was already refused by the check before it. `OrderDaoTest.twoLinesOfOneProductCannotTogetherTakeMoreThanItsStock` was added. Mutation M03 then failed exactly this test.
- **Errors in the assistant's mutation script.** All of them affected only the scratch copy; the mutation checks never changed the project's files.
  - The text that M11 should replace did not exist in the file (a quote too many), so M11 did not run.
  - M14 and M16 replace two lines at once. The script expected Windows line ends (CRLF) because of a wrong check: Git Bash's `grep` reported a CR at the end of every line. Counting the bytes showed that the files use LF, so M14 and M16 did not run.
  - The script backed up a file before every replacement instead of once per mutation. M04 makes two replacements in one file, so putting the file back after M04 left M02's change in the copy, and every later check of the first run ran with it: M05 to M10, M12, M13 and M15.
  - The script's final comparison found the difference in `OrderDao.java`, and a corrected script ran M04, M05, M07 to M11, M14 and M16 again on a new copy. The assistant first missed that M06, M12, M13 and M15 had run on the spoiled copy too. It noticed later, when one result of the first run's M06 could only be explained by M02's leftover change: in the test of 8 orders at the same moment, 8 orders were saved instead of 2. Without the stock check, each refused order had written its order row before the stock UPDATE refused it, and M06's COMMIT kept the row. A third run repeated these four checks on a fresh copy.
- **The Orders page header cut its own button (the assistant's error).** No test found it; the assistant saw it in a screenshot of the end-to-end run.
  - At the app's default window size (1240 × 780), the long subtitle next to the long message after a cancellation ("Order #1 cancelled; its products are back in stock") squeezed the "+ New order" button to "+ New ...". The subtitle and the message were cut as well.
  - The fix, in `orders.fxml`: a shorter subtitle, "Create orders, view their details and cancel them", like the other pages' subtitles, and a minimum width, so that the button is never narrower than its text.
  - The end-to-end run got two checks: the button keeps its full width next to the long message, and the message is not cut.
  - To show that the checks work, the old header was put back into the compiled classes only (the sources were not touched). The first version of the message check still passed: it ran after the 3-second message had disappeared, and an empty label always "fits" (the assistant's error). The check now requires the label to still show the message, and it runs right after the message appears. With the old header, both checks then failed (the button: "width 100.67, needs 123.23"); with the fix, both pass.
- **One failed start of the end-to-end program**, right after a fresh `scripts/build.ps1` build: `NoClassDefFoundError: kg/ecla/techmarket/db/Database`, although the class file existed. The second start passed. This looks like the unresolved start failures of Stage 3 (one suspect is OneDrive syncing the freshly compiled files).
- **One error line in the final first end-to-end run:** a `RejectedExecutionException` from JavaFX's renderer (`PaintRenderJob ... rejected from QuantumRenderer[Terminated ...]`), one line without a stack trace. It was printed after the result line, while the test program was closing JavaFX, and the renderer had already terminated. The cause was not investigated further. The other end-to-end runs had empty error output.
- **Note on the session:** the conversation reached the context limit three times during this stage, at 19:57 and 20:26 on 2026-12-25 and at 00:07 on 2026-12-26, and was replaced with a summary each time. The assistant re-read the files and the result logs before using them.

**Verification**
- **Full test suite, final code:**
  - a clean copy (`pom.xml`, `src` and `lib` copied outside the project): javac compiled 76 main and 30 test files with no warnings; 243 tests, 0 failures, 0 errors, 0 skipped. The suite had 183 tests after Stage 6; the 60 new tests make 243;
  - `mvn -B test` in the project folder: Maven compiled the 76 main and 30 test files itself, so no class compiled by the IDE was used; 243 tests, 0 failures;
  - an earlier clean-copy run, before the last test was added and before the header fix: 242 tests, 0 failures.
- `scripts/build.ps1`: build OK, with no compiler output (110 class files and 14 FXML files).
- **End-to-end runs** of the real application windows with synthetic JavaFX events (no mouse), on temporary databases in a scratch folder outside the project. The final runs:
  1. **First run on a new database: 91 checks passed, 0 failed.**
     - Setup through the app's own pages: two products (a MacBook: 3 in stock, $1,199.99; a mouse: 10 in stock, $25.50) and two customers with phones and addresses.
     - The empty Orders page shows its placeholder.
     - In the new-order window, an empty order, more than the stock, 0, −1 and the same product twice are refused with their messages, and nothing is saved. Enter in the quantity field adds a line without creating the order. "Remove", the subtotals, the total and the summary work.
     - The first order (2 MacBooks and 3 mice) appears in the table, selected; the stock goes from 3 to 1 and from 10 to 7, and the lines store the prices. A second order takes the remaining 7 mice.
     - A price changed in the meantime (a direct database update, like a second copy of the app) is refused with both prices, and nothing is saved; the window updates the line, and the next "Create order" saves the order at the new price, $1,099.00. Stock sold in the meantime is refused the same way, and an out-of-stock product cannot be added.
     - The details window shows the decrypted phone and address and the stored prices (the MacBook then cost $1,099.00).
     - Cancelling: the question names the order, the total and the units; "Keep order" is the default and changes nothing; "Cancel order" returns the stock (MacBooks 0 + 2, mice 1 + 3), the row shows "Cancelled", and the "+ New order" button keeps its full width next to the message.
     - An order cancelled in another window (through the service, like a second copy of the app) returns its stock once (mice 4 + 7 = 11). This page then reports "already cancelled", and the stock is not returned a second time.
     - Search by name in any case and by number, the no-match placeholder, the status filter and "Clear filters".
     - The Dashboard counts 3 orders, its revenue counts only the completed one, and it lists the 3 as recent orders; the Products page shows the new stock.
     - The database file contains the customers' names (the control) but no phone or address.
     - Logout ends the session.
     - The database at the end: 3 orders with 4 lines (#1 and #2 cancelled, #3 completed at the stored $1,099.00); MacBooks 2, mice 11.
  2. **Second start on the same database: 18 checks passed, 0 failed.** The Dashboard and the 3 orders as saved; the stock as left; the details with the stored prices, and the phone and address decrypted with the key of this login. A new order, #4, numbered after the old ones, takes a MacBook (2 → 1), and cancelling it returns it (1 → 2); the mice are untouched. At the end: 4 orders, 5 lines.
  3. **Two app processes ordering the last 2 MacBooks at the same moment**, on a copy of that database. Both windows had accepted the line (they saw 2 in stock), and both pressed "Create order" in the same millisecond. One order was created after 219 ms. The other was refused after 304 ms with ""MacBook Air 13" is out of stock. Remove it from the order.", and its window stayed open. Each process passed its checks (3 and 4). The database then had 5 orders, 6 lines and 0 MacBooks.
  - Before the header fix, the same runs had passed 89 checks (the two width checks did not exist yet) and 18 checks, 0 failed; a race on a copy of that database also created exactly one order, that time for the other process.
- **Logs:** none of the phone numbers, addresses or the password used, in:
  - the standard output and error of the four final end-to-end processes (a control file with the same values was searched the same way, and each value was found);
  - the 56 Maven test report files of the final clean-copy run (the control: the test sources, which contain the values).

  The application code still writes no logs and no console output.
- **The student's real database was never opened.** Its modification time was 2026-12-25 00:04:56 before and after every end-to-end run and at the end of the stage, the same as at the end of Stage 5 and Stage 6.
- **Screenshots reviewed:** the empty Orders page; the new-order window with the refusals, filled in, after a price change and after a stock change; the page after a new order; the details window; the cancel question; the page after a cancellation, before and after the header fix; "already cancelled"; the cancelled order's details; the Dashboard; the page after the restart; both windows of the final race.
- **`git status` and `git diff --stat`** at the end: the 12 changed files (with this log) and the 21 new files described above, nothing else; `t --count HEAD` untracked and untouched; `HEAD` and `origin/main` both at `2c4584a`.

**Not verified:**
- Use with a real mouse and keyboard.
- The student's real database: it was not opened, so the module has not run on the student's own data.
- A database on a network drive.
- Other display scaling settings, window sizes other than the default, and other computers.

**Known limitations**
- **The product form could overwrite a stock change made by another copy of the app.** Fixed after the review, in Prompt 12 (see "Follow-up: the product form and the stock" below).
- **PENDING** is shown, but no feature creates it or changes it.
- **Cancelling trusts the stored lines.** Cancelling an order inserted outside the app, whose stock was never taken, still adds its quantities to the stock.
- **Dates without a time:** orders store only the date, the existing format. Orders of the same day are listed by number.
- **Product names are not stored with the lines**, only the prices. A renamed product shows its new name in old orders.
- **Stock above the product form's limit:** returning stock can raise a quantity above 1,000,000, the form's limit. The form then refuses to save that product until the quantity is lowered.
- **Money is stored as SQLite REAL**, the existing schema. The app calculates with BigDecimal and rounds to cents when reading. The dashboard's sums are calculated by SQLite.
- **A database on a network drive:** the transactions rely on SQLite's file locking, which is not reliable on network file systems (as in Stage 6).

### Follow-up: the product form and the stock (Prompt 12)

**Prompt 12** (in English; 2026-12-26 00:20), after the student's review of Stage 7:
- **The product form:**
  - inspect the product edit flow and the update in `ProductDao`;
  - add optimistic concurrency protection for the stock: detect that the stock changed after the edit form loaded the product, and never overwrite the newer quantity silently;
  - show a clear message and refresh the product data, so the user can review the current stock;
  - keep normal editing when the stock did not change;
  - test with two independent DAO or service instances or connections, and verify that an order made meanwhile cannot have its stock change overwritten by an older edit form.
- **Mutation M02:**
  - keep the condition `WHERE quantity >= ?` of the stock UPDATE;
  - add or strengthen a test proving that this UPDATE itself refuses too little stock, even when the earlier stock checks are bypassed;
  - do not weaken the rollback.
- **Verification:** the full Maven suite and `scripts/build.ps1` again; temporary databases only; this log with the real results.
- **Rules:** no change to unrelated modules; no commit, no push; do not add `t --count HEAD`; wait for the review.

**Commits:** none at the time; committed later together with Stage 7 as `5b274da` (Prompt 13).

**What the assistant found.** The Products page passed the table's row to the form, the form kept only the product's id, and `ProductDao.update` wrote the form's absolute quantity with `WHERE id = ?` alone.

**What the assistant changed (5 application files, no schema change):**
- **`ProductDao.update(product, loadedQuantity)`**:
  - runs `UPDATE products SET … WHERE id = ? AND quantity = ?`, with the stock the form loaded, in a `BEGIN IMMEDIATE` transaction (`Transactions.immediate`);
  - if no row changed, it reads the product again in the same transaction. If the product no longer exists, it returns false, as before. Otherwise it throws `ProductDao.StockChangedException` with the loaded stock and the product as it is now, and nothing is written: not the stock, the name or the price.
- **`ProductService`:**
  - `save(Product loaded, ProductInput input)` replaces `save(Long id, …)`; `loaded` is the product as the form loaded it, or null for a new product;
  - the refusal becomes `ProductService.StockChangedException`, a `ValidationException` with the current product. Its messages:
    - on top of the form: "The stock changed from 20 to 18 while this form was open, for example because of an order. Nothing was saved. The quantity now shows the current stock; click Save again to save your changes with it.";
    - if the user had typed another quantity, the message ends instead: "…instead of the 25 you entered; check it and click Save again.";
    - under the quantity field: "Changed from 20 to 18 meanwhile";
  - `find(id)`: the product as it is now, or the existing "This product no longer exists" message.
- **`ProductFormController` and `ProductFormDialog`:** the form keeps the product it loaded. After a stock refusal, the quantity field shows the current stock, and the next save is compared with that stock. The other fields keep what the user entered.
- **`ProductsController.edit`:** reads the product again before opening the form, so "since the form loaded" means exactly that, not "since the table was loaded". A product deleted in another copy of the app is reported, and the table is read again.
- **Normal editing** is unchanged when the stock did not change: the update then changes exactly one row, as before.

**Tests: 10 new, and 9 test files changed.**
- **New tests:**
  - `ProductDaoTest.anOrderMadeAfterTheFormLoadedTheProductIsNotOverwritten`: an order from an independent `Database` and `OrderDao` takes 2 of 20; the form's update is refused, and every column is unchanged; with the current stock the same edit is saved, and the order's 2 stay sold;
  - `ProductServiceTest`:
    - `anOrderMadeWhileTheEditFormWasOpenIsNotOverwritten`: the exact messages; nothing saved; then saved with the current stock;
    - `aQuantityEnteredWhileTheStockChangedIsNotSavedWhetherTheStockWentDownOrUp`: an order (20 → 18) and then its cancellation in another copy (18 → 20); both refusals keep the stock as the other copy left it;
    - `aFormSaveAndAnOrderAtTheSameMomentNeverLoseTheOrder`: 20 rounds; in each round, a form save (restock +10) and an order of 2, each in its own service or DAO with its own connections, start at the same moment. The result must be either "form first, then the order takes 2 from the new quantity" or "order first, form refused";
  - `ProductFormDialogTest` (the real form):
    - `anOrderMadeWhileTheFormIsOpenIsShownAndNotOverwritten`: the form stays open, shows the message and the current stock, keeps the new price; the second Save saves;
    - `aQuantityTypedWhileTheStockChangedIsReplacedByTheCurrentStockAndNamed`;
  - `ProductsScreenTest`:
    - `editOpensTheFormWithTheStockAsItIsNowNotAsTheTableLoadedIt`;
    - `editingAProductDeletedInAnotherCopyIsReportedInsteadOfOpeningTheForm`;
  - **for M02**, `OrderDaoTest.theStockUpdateItselfRefusesStockThatIsGoneAfterEveryEarlierCheck` and `OrderServiceTest.theStockUpdateRefusesEvenWhenEveryEarlierCheckWasPassed`:
    - the service's check (when the line is added) and the DAO's check before writing both see 5 laptops and accept 3;
    - a test trigger then sets the stock to 1 as soon as the line is written, so only the condition of the stock UPDATE can refuse;
    - the tests check the refusal ("1 available, 3 in the order.") and that the order, its line and the trigger's change are all rolled back.
- **Changed tests:** every update call now passes the product as loaded. The order tests that change a price "in another window" pass the product read just before, as a form opened at that moment would.
  - `ProductDaoTest`, `CategoryDaoTest`: the loaded stock is passed to `update`;
  - `ProductServiceTest`: also checks that `find` reports a deleted product;
  - `OrderServiceTest`, `OrderFormDialogTest`, `OrderDetailsDialogTest`;
  - `ProductsScreenTest`: the edit test compared the product given to the form with `assertSame`, as the same object as the table's row. Since the page now reads it again, the test compares with `assertEquals`.
- **The new tests use temporary databases only;** customers for their orders are inserted with PreparedStatement.

**Mutation checks** on a scratch copy, never in the project. Each check ran the 9 affected test classes (116 tests); Maven compiled 76 main and 30 test files every time. At the end of each run, all 122 files under `src` and `pom.xml` of the copy were identical to the project.

| | Protection removed | What failed |
|---|---|---|
| P1 | `AND quantity = ?` in the product UPDATE | 6: the DAO test, the three service tests and the two form tests. The 20-round test failed in round 1: the order's 2 were lost (110 instead of 108). |
| P2 | The form does not put the current stock into the field | 2 `ProductFormDialogTest` tests |
| P3 | The form keeps comparing with the old stock | 2 `ProductFormDialogTest` tests |
| P4 | The page opens the form with the table's row | 1: `ProductsScreenTest.editOpensTheFormWithTheStockAsItIsNowNotAsTheTableLoadedIt` |
| M02 | The DAO's stock check before the UPDATE | Nothing, as expected (see below). |
| M03 | The condition `quantity >= ?` of the stock UPDATE | 3, both new tests among them (before: 1). SQLite's CHECK stopped the negative stock, but as a database error instead of the refusal. |
| M06 | `COMMIT` instead of `ROLLBACK` | 7, both new tests among them (before: 5): their order row, line and trigger change were committed. |

**About M02.** M02 removes the DAO's check before the stock UPDATE. As far as the stored data is concerned, nothing changes: the condition of the UPDATE refuses the same orders with the same available quantity, and the rollback removes the order row already written. A test that looks only at the database cannot tell the two apart, so M02 surviving is expected. What the review asked for is now proven directly: the two new tests reach the UPDATE with every earlier check passed, and they fail when its condition is removed (M03) or the rollback is replaced (M06). The check before the UPDATE was kept; it refuses before anything is written.

**AI errors and problems found**
- **An error in the assistant's mutation script:** P2 and P3 first replaced a line with a comment starting with `//`. Git Bash rewrites command arguments that start with a slash as Windows paths, so the copy received `/ not shown`, which does not compile, and the two checks gave no result. They were run again with replacements that do not start with a slash (`if (false) …`, `changed.current();`); the table shows that run.
- **A full test run was killed** when the Claude Code session shut down. It was run again from the start on a new clean copy (see Verification).

**Verification**
- A clean copy (`pom.xml`, `src` and `lib` copied outside the project): Maven compiled 76 main and 30 test files with no warnings; **253 tests, 0 failures, 0 errors, 0 skipped**; BUILD SUCCESS. Before the fix there were 243; the 10 new tests make 253. Per changed class: `ProductDaoTest` 10, `ProductServiceTest` 25, `ProductFormDialogTest` 9, `ProductsScreenTest` 12, `OrderDaoTest` 16, `OrderServiceTest` 24; `CategoryDaoTest` 9, `OrderFormDialogTest` 6 and `OrderDetailsDialogTest` 5 are unchanged in number.
- `mvn -B test` in the project folder: 253 tests, 0 failures. Maven reported "Nothing to compile" there: the classes had been compiled by the IDE (see Open items), so the clean copy is the definitive result.
- `scripts/build.ps1`: build OK, 112 class files (the two new exception classes) and 14 FXML files.
- The 56 test report files of the clean run: none of the phone numbers, addresses or the password used in the tests (the control, the test sources, contains each of them).
- No end-to-end run of the application windows was made for this fix; the real product form was tested with synthetic JavaFX events in `ProductFormDialogTest`.
- The student's real database was not opened; its modification time was still 2026-12-25 00:04:56 at the end.

**Known limitations of the fix**
- **Only the stock is protected.** If two copies of the app edit the name, the price or the minimum stock of the same product at the same time, the later save still wins, as before.
- **A refusal even when only the price was changed:** if the stock changed while the form was open, the form refuses even when the user did not touch the quantity; one more Save keeps the current stock. Saving the other fields without the quantity in that case would avoid the extra click; it was not done, so that the user always sees the current stock before saving.
- **A stock that changes and comes back** (an order and then its cancellation) while the form is open is not detected; the form's quantity is then still the current one, so nothing is lost.

---

## Stage 8 — Reports module (part of brief Phase 5)

**Prompt 13** (in English; 2026-12-26 02:15), after the student's review of Prompt 12: create exactly one local commit for Stage 7 and Prompt 12 with the message "Implement Orders module and protect concurrent stock updates". First check that `HEAD` and `origin/main` are both `2c4584a`, review the staged files, exclude `t --count HEAD`, temporary databases, screenshots, logs, scratch files and build output, and run the tests again if any source file changed after the last 253-test run. No push, no amend, no destructive commands.

**What the assistant did for Prompt 13:**
- It confirmed that `HEAD` and `origin/main` were both `2c4584a`.
- It compared `src` and `pom.xml` byte for byte with the clean copy in which the 253 tests had passed. They were identical; only this file had changed after that run, so the tests were not run again.
- It staged `AI_LOG.md` and `src` by name: 42 files, 21 modified and 21 new. No other file was staged.
- It committed `5b274da` at 02:16 with the student's message plus a short description and the `Co-Authored-By` line. It did not push. `t --count HEAD` stayed untracked.
- That commit contains this file as it was before the commit, so its Stage 7 parts still said "not committed". This stage corrects those lines.

**Prompt 14** (Claude Opus 5.5; in English; 2026-12-26 02:21). Replace the Reports placeholder with a working Reports module. Its requirements:
- **Constraints:** keep the layered architecture and the existing conventions and design; no new dependencies unless absolutely necessary; do not touch the real database; no commit, no push; leave `t --count HEAD` and unrelated files alone; read this log and the relevant source files first.
- **Summary cards:** total orders, completed orders, cancelled orders, revenue from completed orders only, units sold from completed orders only, and the average completed order value. Cancelled orders never count as revenue or units. Use the existing schema and status values; no duplicate columns or unnecessary tables.
- **Date filters:** Today, Last 7 days, Last 30 days, This month, All time. The filter updates every figure and chart; empty results must not cause errors.
- **Sales analysis:** revenue over time, number of orders over time, the top 5 products by quantity, the top 5 customers by completed-order spending; only completed orders count; JOINs where appropriate; PreparedStatement for every query.
- **UI:** the existing light design; JavaFX charts; currency formatting and empty-state messages; refresh when the page opens and when the filter changes; no long database work on the JavaFX thread; no charts with fake or hard-coded data.
- **Architecture:** SQL in the DAO, rules and calculations in the service, controllers only for the UI; try-with-resources; no encrypted customer data in reports; no SQL injection; graceful database errors; no N+1 queries; cancelled orders excluded consistently.
- **Tests** on temporary databases that check real SQL results: an empty database, completed, cancelled and mixed orders, date filtering, revenue, units, average, the top 5 products and customers, orders with several lines, and orders outside the range.
- **This log:** a Stage 8 section with the features, files, queries and calculations, tests and results, limitations, and the manual checks that were not made.
- **Validation:** the full Maven suite, the build script, every FXML file loading, the earlier modules' tests, the real database untouched, and `git status`. Quote: "If a requirement cannot be implemented safely with the existing schema, explain the issue instead of inventing a workaround."

**Prompt 15** (in English; 2026-12-26 02:41), sent while the mutation checks were running: wait for them and report which mutations survived, run the full suite in a clean copy and the build script again, check that all 15 FXML files are covered, and finish this section with the real results. No new feature, no commit, no push.

**Commits:** none during the stage (Prompts 14 and 15 forbid a commit and a push). Committed later together with Stage 9 (Prompt 17).

**What the assistant found before writing code**
- The schema already holds everything the reports need: `orders.status` is `PENDING`, `COMPLETED` or `CANCELLED` (a CHECK constraint), `orders.order_date` is `YYYY-MM-DD` text written by `LocalDate.now().toString()`, `orders.total` is stored when the order is created, and each `order_items` row keeps its `unit_price`. No column or table was added.
- The app saves every new order as `COMPLETED` and never creates `PENDING`. The reports therefore count only `COMPLETED` as sales. A `PENDING` row, which only another program could write, appears only in "Total orders".
- The Dashboard (Stage 2) counts revenue as `status <> 'CANCELLED'`, which would include a `PENDING` row. The Dashboard was not changed (Prompt 14: no unrelated changes); the difference matters only for such a row. See "Known limitations".
- `OrderDao.create` already takes the order date as a parameter, so tests can create real orders on chosen days through the same transaction the app uses.

**What the assistant built (9 new application files, 5 changed ones, no schema change)**
- `model/ReportPeriod` (the five filters), `model/SalesReport` (everything the page shows), `model/SalesPoint` (one day or month of the timeline), `model/TopProduct`, `model/TopCustomer`. `TopCustomer.toString()` prints only the id, like `Order`, so a customer's name cannot reach a log through it.
- `dao/ReportDao`: five read-only queries, all with PreparedStatement and try-with-resources, all run on one connection inside one read transaction (`Transactions.read`, new, see below):
  - counts and revenue: one query over `orders` with conditional sums (`SUM(CASE WHEN o.status = ? …)`), so the three counts and the revenue come from one pass;
  - units sold: `order_items JOIN orders`, completed orders only;
  - the timeline: completed orders grouped by `substr(order_date, 1, 10)` (day) or `substr(order_date, 1, 7)` (month), with the length bound as a parameter;
  - the top products: `order_items JOIN orders JOIN products`, grouped by product, ordered by units, then revenue, then name, then id, `LIMIT ?`;
  - the top customers: `orders JOIN customers`, grouped by customer, ordered by money spent, then the number of orders, then name, then id, `LIMIT ?`. Only `customers.id` and `customers.name` are selected; the encrypted phone and address columns are never read, so a report needs no key.
  - Every query takes the same range, `(? IS NULL OR o.order_date >= ?) AND (? IS NULL OR o.order_date < ?)`: the first day included, the day after the last excluded, and a null bound for "all time". ISO dates sort as text in date order, so this is a plain text comparison.
  - The statuses are bound from `OrderStatus.COMPLETED.name()` and `OrderStatus.CANCELLED.name()`; no value is concatenated into SQL.
  - Money is added up in whole cents, `CAST(ROUND(x * 100) AS INTEGER)`, and turned into `BigDecimal` with 2 decimals, because SQLite stores the amounts as REAL: adding 0.10 three times as doubles gives 0.30000000000000004.
  - The number of queries is fixed (five per load), whatever the number of orders, products or customers; there is no query per row.
- `service/ReportService`: the rules.
  - Every period except All time ends today and includes today: Today; Last 7 days = today and the 6 days before; Last 30 days = today and the 29 days before; This month = the 1st of the month to today; All time = no limit (so it also counts an order dated after today, which the app never creates).
  - "Today" comes from a `Clock`, the computer's clock and time zone by default, the same days as the dates of new orders. Tests pass a fixed clock.
  - Average order value = revenue / completed orders, rounded half-up to the cent; 0.00 when there is no completed order (no division by zero).
  - The timeline gets one point for every day of the period, or for every month from the first to the last month with sales in "All time"; days and months without sales get zero, so the chart axis has no gaps.
- `controller/ReportsController` and `fxml/reports.fxml`: the page, in the Dashboard's style (cards, `stat-value`, the same chart styles).
  - The filter (a ComboBox; it starts at Last 30 days) and the dates it covers, for example "Feb 14, 2026 – Mar 15, 2026".
  - Six cards in two rows; a bar chart of revenue and a line chart of completed orders per day (per month for All time); two tables for the top 5 products (rank, product, units, revenue) and customers (rank, customer, orders, spent).
  - "No completed orders in this period." instead of the charts when there are no sales, and a placeholder text in each empty table.
  - The report is read on a worker thread with the existing `Async`, when the page opens (Main loads the page again each time it is chosen) and when the filter changes. A counter drops a result that arrives after a newer filter was chosen, so a slow earlier load cannot overwrite it.
  - A database error is shown in the page's error banner ("Could not load the report: … Open the page again or choose another period to retry."), and every card, chart and table is cleared, so no figure of another period is left next to the error.
- Changed: `MainController` (the Reports button opens `reports.fxml` instead of the placeholder), `AppContext` (creates the `ReportService`), `Transactions` (new `read`, see below), `Format` (two date formats: "Mar 9" and "Mar 9, 2026"), and `app.css` (the line chart in the accent color; 2 lines).
- `Transactions.read(connection, work)` runs the work between a plain `BEGIN` and `COMMIT`. In SQLite a deferred transaction takes the shared lock at its first SELECT and keeps it until COMMIT, so no other connection can commit between the five queries; the cards, charts and lists describe the same moment. It takes no write lock. `immediate` and `read` now share one private method; the behavior of `immediate` did not change (the Stage 7 tests pass).

**Tests: 35 new in three new classes, one test extended, and one new test helper**
- `dao/SalesData` (test helper): creates products, customers and orders in a temporary database. Orders are created and cancelled through the real `OrderDao`, so they are stored exactly as the app stores them. Only a `PENDING` order is inserted by hand. Each customer gets placeholder text in the encrypted columns, which a report must never read.
- `ReportDaoTest` (15, the SQL itself):
  - an empty database: zeros, empty lists, no error;
  - sums exact to the cent (3 × 0.10 = 0.30), and an amount whose double lies just below the cent (1.15);
  - a cancelled order: counted as cancelled, absent from revenue, units, the timeline and both rankings;
  - only cancelled orders; a `PENDING` order (in the total count only);
  - the first day of the range included and the end day excluded; orders outside the range absent from every figure, the counts included; a range open on one side;
  - grouping by day and by month;
  - the product ranking across orders and lines, equal units broken by revenue, at most 5;
  - the customer ranking, equal spending broken by the number of orders, at most 5;
  - the limit bound as a parameter;
  - a later order and a cancellation seen by the next load (the read lock is released);
  - a database error turned into `DataAccessException`.
- `ReportServiceTest` (13, the rules on a real database, today fixed at 2026-03-15):
  - an empty database for all five periods, with the right number of zero points;
  - one order on each side of every period boundary, so each filter must take exactly its orders: Today, Last 7 days, Last 30 days, This month and All time each have their own expected counts, revenue, units and average;
  - the first and last day of each period; "This month" and "Last 7 days" on the 1st of a month;
  - cancelled orders excluded from every sales figure; only cancelled orders; a cancellation changing the next report;
  - orders with several lines;
  - the average rounded half-up (0.05 / 2 = 0.03, where half-even would give 0.02);
  - the daily and monthly timelines with zero days and months;
  - the top lists of a period; at most five entries while the figures still count every order.
- `ReportsScreenTest` (7, the real page on the JavaFX thread, no window):
  - an empty database: zeros, the empty-state text instead of the charts, empty tables;
  - the cards of three periods, changed by the filter, and the dates shown;
  - the chart labels and values for 7 days and for all time;
  - the ranks, units and money in the table cells;
  - a database error: the banner, "—" on every card, the charts and tables cleared;
  - a slow load for an earlier filter that finishes last does not replace the newer one;
  - the five filters and the default.
- `ScreensSmokeTest` (extended): after creating an order, the sidebar's Reports button opens the real page, which shows 1 completed order and $99.50; then the Settings button shows the placeholder page, now used only by Settings, so every FXML file of the app is loaded by some test (see "Verification").

**Mutation checks.** Each check broke one rule on purpose in a scratch copy, never in the project, ran the three new test classes, and put the file back. Without a mutation, all tests passed. The first run (34 tests) caught 18 of 19; R7 survived. After a test was added for it, R7 was run again (35 tests) and caught, so all 19 are caught now. The other 18 were not run again; only that test was added in between.

| Mutation | Failing tests |
|---|---|
| R1: every order counted in the revenue card | 9 |
| R2: every order counted in the units sold | 9 |
| R3: the end day included in the range | 5 |
| R4: the first day left out of the range | 13 |
| R5: products ranked by revenue instead of units | 4 |
| R6: equal spending ranked by fewer orders first | 1 |
| R7: no rounding to whole cents (`total * 100` cut off) | first 0 (survived), then 1 with the new test |
| R8: every order counted in the timeline | 8 |
| R9: every order counted in the customer ranking | 7 |
| S1: Last 7 days covers 8 days | 8 |
| S2: This month starts one day early | 4 |
| S3: the average rounded half-even | 3 |
| S4: days and months without sales left out of the timeline | 5 |
| S5: today left out of the range | 14 |
| S6: Last 30 days covers 31 days | 4 |
| C1: an outdated result is not dropped | 3 |
| C2: the cards are not cleared after a database error | 1 |
| C3: empty charts shown instead of the empty-state text | 1 |
| C4: the product table is not cleared after a database error | 1 |

There was no mutation for the status condition of the product ranking or for `Transactions.read`.

**AI errors and problems found**
- The first test draft did not compile (a missing cast to `ScrollPane`), and its product-ranking test was needlessly complicated. Both were fixed before the first successful run.
- The survivor R7 showed that no test amount needed the rounding: 3 × 0.10 comes out right without it. The new test uses 1.15, whose double times 100 is 114.99999999999999; without the rounding the report shows 1.14.
- A comment in `ReportDao` and the draft of this section claimed that the date condition can use the index `idx_orders_date`. `EXPLAIN QUERY PLAN` on an in-memory scratch database showed a full scan of `orders`. The comment was corrected; the query was kept (see "Known limitations").
- The mutation script's last comparison said that its copy differed from the project. The only difference was `ScreensSmokeTest`, which had been extended in the project after the copy was made; the mutation runs do not use that class.

**Verification**
- Full Maven suite in a new clean copy of the final sources: **288 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS**. Maven compiled the 84 main and 34 test files itself. The suite had 253 tests before this stage. The run used three test JVMs side by side (`-DforkCount=3`) to save time; `pom.xml` was not changed.
- The tests of authentication, Products, Categories, Customers and Orders are part of that run and pass.
- `scripts/build.ps1`: "Build OK", exit code 0, 125 class files and 15 FXML files.
- All 15 FXML files are loaded by the tests. `ScreensSmokeTest` loads 10 through the real navigation: register, login, main, dashboard, products, categories, customers, orders, reports and module-placeholder. The other 5 are dialogs, which the smoke test does not open; each is loaded by its own test class: category-form, customer-form, product-form, order-form and order-details.
- The real database was not opened. Its modification time is still 2026-12-25 00:04:56 (only this file property was read).
- `HEAD` is still `5b274da` and `origin/main` is still `2c4584a`. Nothing was committed or pushed. `t --count HEAD` is untouched and untracked.

**Not verified (no manual GUI check was made)**
- The app was not started, and nobody has looked at the Reports page on a screen. The tests load the real page without a window: they check texts, values and visibility, not the look.
- So these are open: the layout at different window sizes, the colors, whether the day labels of a 30-day chart are readable, and how the page feels with real data.
- Speed with a large number of orders was not measured.

**Known limitations**
- The date condition allows an open bound with `? IS NULL OR …`, so SQLite scans all orders instead of using the date index. The work is off the JavaFX thread, and a small store has few orders; with very many, separate queries for "All time" and for a date range would be faster.
- The Dashboard's revenue counts everything except `CANCELLED`, the Reports only `COMPLETED`. The two differ only if another program writes a `PENDING` order.
- Reports use the date an order was created; the schema stores no cancellation date. Cancelling an old order therefore changes the report of the period in which it was created.
- An order date that is not `YYYY-MM-DD`, which only another program could write, can make "All time" fail with the page's error message.
- No test proves with a second connection that the five queries see one snapshot; this rests on how SQLite transactions work. While a report is being read, a save waits briefly.
- A page that stays open does not refresh by itself: a sale made in another copy of the app, or a new day, appears when the page is opened again or the filter is changed.
- Reports cannot be exported or printed, and there is no custom date range; Prompt 14 did not ask for them.

---

## Stage 9 — Settings: backup and restore (brief Phase 6)

**Prompt 16** (Claude Opus 5.6; in English; 2026-12-26 15:18). Implement a complete and reliable Backup & Restore in the Settings section. Its requirements:
- **Order of work:** inspect the code first, explain the plan briefly, then implement it. If a safe replacement is difficult in this architecture, explain the problem before choosing a solution.
- **Backup:** a "Create Backup" button; a FileChooser; a default name with the date, the time and `.db`; no overwriting without confirmation; a consistent file, also in WAL mode (no plain copy of the live file, SQLite's online backup preferred); a clear success or error message.
- **Restore:** a "Restore Backup" button; a FileChooser; a confirmation that can be cancelled safely. Before anything is replaced: a valid SQLite file, `PRAGMA integrity_check`, the expected tables and schema, a compatible version. A staged copy, no open connections, safe handling of WAL and SHM files, the original kept if anything fails, never a partly restored state.
- **After a restore:** the session and the encryption key cleared, the login screen, a new sign-in.
- **Data safety:** the real database must not be touched; temporary databases for tests; no change to existing records or migrations; encryption and authentication stay as they are; no passwords, keys or private data in logs or messages.
- **UI:** the existing design; the last result; meaningful errors; buttons disabled while an operation runs; no file or database work on the JavaFX thread.
- **Architecture:** no backup logic in the controller, no unnecessary dependencies, try-with-resources, no technical details in messages.
- **Tests:** 6 backup cases and 10 restore cases (all listed in the table under "Tests").
- **Validation and limits:** the full suite, the build script, every FXML file, compiler warnings, the working tree, the real database unchanged; no commit, no push, no other stage.

**Commits:** none during the stage (Prompt 16 forbids a commit and a push). Prompt 17 (2026-12-26 17:00) then allowed one local commit for Stage 8 and Stage 9, without a push. Before it, the full suite in a new clean copy (372 tests, 0 failures, 0 errors, 0 skipped) and `scripts/build.ps1` ("Build OK") were run again.

**What the assistant found before writing code**
- Every DAO call opens its own short connection from the one `Database` object in `AppContext`. There is no long-lived connection to close, but a worker thread (a report, a search) can have one open at the moment of a restore, and `Database` did not know which connections were open.
- The JDBC driver already offers SQLite's online backup, so no dependency was needed. Experiments with scratch databases showed two traps: a failed copy is reported only as a return code, not as an exception, and the driver's `restore()` answered OK in a case in which nothing had been restored. The app therefore uses only the driver's `backup()` and always checks the code.
- TechMarket keeps its database in SQLite's default journal mode, but any SQLite tool can switch the file to WAL mode for good. In an experiment, a plain copy of such a file lost the latest record; the online backup did not.
- No version ever set `PRAGMA user_version`, so every TechMarket database has version 0. The six table definitions are the same in every committed version of `Database.java`; only the one-account trigger came later (Stage 6). So the current version can stay 0 and no database has to be changed. The first version that changes a table must raise the number.
- Only Settings still used the placeholder page.

**Main decision: the content of the database file is replaced, not the file itself.** The assistant explained this plan to the student before writing code. Prompt 16 prefers to stage the backup, validate it and then replace the active database. The app does that, but its last step copies the checked file *into* the current database with SQLite's online backup, in one SQLite transaction, instead of swapping two files. The reasons:
- On Windows a file that SQLite has open, for example in a second TechMarket window, cannot be replaced.
- A `-wal` or `-journal` file left over from the old database would be applied to the new file and could damage it.
- A swap takes several steps. A crash between them would leave no database, and the app would create an empty one at its next start.
- With one transaction, SQLite itself makes sure that the file has either the old or the new content, and it looks after its own `-wal`, `-shm` and `-journal` files.

**What the assistant built (9 new application files, 7 changed, 2 removed; no schema change, no new dependency)**
- `service/BackupService`: the steps of a backup and of a restore, and the messages for the user. `service/StagedBackup` is a checked backup that waits for the user's answer; `service/TemporaryDatabase` is a temporary file that is deleted together with everything SQLite may put next to it.
- `db/DatabaseCopy` copies a whole database, `db/DatabaseValidator` checks a file, `db/InvalidDatabaseException` says why a file is refused (one sentence for the user; the technical detail stays in the exception). `model/BackupResult` is the file, its size and the time.
- `controller/SettingsController` and `fxml/settings.fxml`: two cards, Backup and Restore, each with a short description and one button; the last backup since the app was started; the result of the last operation below the cards, green or red. The controller only asks and shows. Every file and database operation runs on a worker thread through the existing `Async`. While one runs, both buttons and the whole menu, Logout included, are disabled.
- Changed: `Database` (remembers the connections it hands out; new method `exclusively`, see "How a restore works"; `SCHEMA_VERSION`; the SQL that creates the tables moved into its own method without a change, so that the validator can run it in memory), `SqlErrors` (`isBusy`), `UserDao` (`usernames`: names only), `AppContext` (creates the service), `Format` (a date with the time, a file size), `MainController` and `main.fxml` (Settings opens the real page; the menu can be locked).
- Removed: `ModulePlaceholderController` and `module-placeholder.fxml`, because no page uses them any more. Both are committed in Git without local changes, so they can be brought back.

**How a backup works**
1. The user chooses a folder and a name in the system's save dialog; `techmarket-backup-<date>_<time>.db` is suggested, and a name without `.db` gets it. If the file exists, the app asks before replacing it. The current database is refused as a target.
2. SQLite's online backup copies all pages in one step into a temporary file in the data folder. That is one moment of the database with committed records only, in every journal mode. The copy itself is set to the normal journal mode, so one file is enough.
3. The copy goes through the same check as a file that is to be restored, so a damaged database never replaces an older, good backup.
4. The checked copy is written next to the target under another name, forced to the disk and then renamed. If writing fails, an existing backup is still intact. Without permission to replace, the rename fails if the name is taken.

**How a restore works**
1. The chosen file is copied into the data folder, together with a `-wal` or `-journal` file next to it. All checks run on this private copy. Neither the chosen file nor the current database is touched, and exactly what was checked is restored later.
2. The checks run (see the next table). The first problem ends the restore with its reason and "Nothing was changed."
3. The copy gets what the app adds at every start if an older version lacks it, for example the one-account trigger.
4. A question names the file, its number of products, customers and orders, and the username to sign in with. It says that all current data will be replaced, that the current data is kept in a separate file, that the user will be signed out, and that other TechMarket windows should be closed first. "Cancel" deletes the private copy and changes nothing.
5. After "Restore" the copy is checked once more. Then `Database.exclusively` refuses new connections to all other threads of the app and waits up to 5 seconds for the open ones to close; none is cut off.
6. The current database is saved as `techmarket-before-restore-<date>_<time>.db` in the data folder. If that fails, nothing is replaced.
7. The content is replaced in one transaction. If another program has locked the database, the app tries again for about 2 seconds and then says that the database is in use; nothing was changed.
8. `AuthService.logout()` ends the session before any other thread can open the restored database: the key in memory is overwritten with zeros and the user is removed. The login screen opens and says that the username and password of the backup are valid now, and where the previous data is. Nobody is signed in automatically.

**How a file is checked** (`DatabaseValidator`, in this order)

| Check | Refuses, for example |
|---|---|
| The first 16 bytes are those of every SQLite file | a text file; an empty file, which SQLite itself accepts as an empty database |
| `PRAGMA integrity_check` answers `ok` | a damaged table, a file copied only in part, an index that does not match its table |
| `PRAGMA user_version` is the version of the app (0) | a backup from a later version |
| All six tables exist | an incomplete file, the database of another program |
| Columns, foreign keys and UNIQUE rules of every table equal those of an empty database that the app creates in memory | a missing column, another column type, a missing foreign key, another delete rule |
| Every trigger is TechMarket's own | a trigger that would change records without the app |
| `PRAGMA foreign_key_check` finds nothing | an order of a customer that does not exist |
| There is at least one account | a file with which nobody could sign in |

Additional tables and ordinary indexes are accepted. The app's own indexes and its trigger may be missing, because older versions had fewer of them.

**Security**
- Phones and addresses are copied as ciphertext and stay AES-GCM encrypted in every copy. The key is never written: a test searches a backup for the phone, the address, the password and the bytes of the key and finds none of them.
- The rest of the file is not encrypted. Whoever has the file can read names, emails, orders and the password hash (PBKDF2, needed for the next sign-in). The page says that names, emails and orders are readable and advises to store the file where only the user has access.
- Temporary copies and the kept previous database lie in the data folder (`~/.techmarket`), not in the system's temporary folder.
- Error messages are fixed sentences. SQL errors stay in the exceptions; the app writes no log and prints nothing.
- All SQL, the PRAGMAs included, runs through PreparedStatement, and the table names in the checks are bound as parameters. Connections, statements, result sets and streams are in try-with-resources.

**Tests: 84 new in six new classes, one changed, one new test helper**

| Required by Prompt 16 | Test (in `BackupServiceTest` if no class is named) |
|---|---|
| Successful backup | `aBackupIsSavedAsOneFileUnderTheChosenName`; `SettingsScreenTest.createBackupSavesTheChosenFileAndSaysSo` |
| Expected tables in the backup | `aBackupHasEveryTableIndexAndTrigger` |
| Representative records in the backup | `aBackupHasEveryRecord` (every row of every table) |
| Consistent in WAL mode | `aBackupOfADatabaseInWalModeHasTheRecordsThatAreNotInTheDbFileYet` (a plain copy loses the record there) |
| Destination exists | `anExistingFileIsReplacedOnlyWithPermission`; `SettingsScreenTest.anExistingFileIsReplacedOnlyAfterAsking` |
| Invalid destination or filesystem failure | `aFolderThatDoesNotExistIsAnErrorThatTheUserCanUnderstand`, `ifTheFileCannotBeReplacedNoPartOfABackupIsLeftBehind` |
| Successful restore with the expected records | `aRestoreBringsBackEveryRecordOfTheBackup` (every row of every table) |
| Invalid SQLite file | `aFileThatIsNotADatabaseIsRefused` |
| Failed integrity check | `aBackupThatFailsTheIntegrityCheckIsRefused` |
| Missing required tables | `aBackupWithoutARequiredTableIsRefused`; `DatabaseValidatorTest.everyTableIsRequired` |
| Incompatible schema version | `aBackupOfANewerSchemaVersionIsRefused` |
| A failed restore preserves the original | `whileAnotherProgramUsesTheDatabaseNothingIsRestored`, `aDatabaseFileThatCannotBeWrittenIsNotReplaced`, `ifThePreviousDatabaseCannotBeKeptNothingIsRestored` |
| A cancelled restore changes nothing | `SettingsScreenTest.cancellingTheQuestionChangesNothing` |
| Existing connections | `aReportThatIsStillReadingFinishesFirstAndWithTheOldData`, `ifAConnectionOfTheAppStaysOpenNothingIsRestored`; `DatabaseTest` |
| Session and key cleared | `aRestoreEndsTheSessionAndClearsTheKeyFromMemory` |

- `db/DatabaseContent` (test helper) reads every row of every table and the whole schema, so that two databases can be compared completely, and damages a file on purpose.
- `DatabaseTest` (5): `exclusively` refuses other threads, waits for open connections, does not start if one stays open, and always gives the database back.
- `DatabaseCopyTest` (8): exact content, records that are only in the `-wal` file, uncommitted records left out; a locked or write-protected target stays as it was; a locked source is an error, not an empty copy.
- `DatabaseValidatorTest` (22): every row of the table of checks; older versions and additional tables accepted; the check changes nothing.
- `BackupServiceTest` (36): the whole procedure with real files, in a folder with a Cyrillic name. Besides the required cases: the current database refused as target and as backup, a damaged database that must not replace a good backup, undoing a restore with the kept file, restoring on "another computer" with another account, a write-protected backup, a chosen file that changes while the question is open, a database with several accounts.
- `SettingsScreenTest` (11): the real page on the JavaFX thread, without a window. Test answers replace the system's file dialogs and the questions.
- `FormatTest` (2): the date with the time and the file size. `ScreensSmokeTest` (changed): the Settings button opens the real page.

**Mutation checks.** Each check broke one rule on purpose in a scratch copy, never in the project, and ran the test classes of that part. Without a mutation, all 84 tests passed. All 40 mutations were caught. After one test had been rewritten (see "AI errors"), D1 to D4, S9 and the run without a mutation were repeated; the others were not, because nothing else had changed.

| Mutation | Failing tests |
|---|---|
| D1: other threads get connections during a restore | 1 |
| D2: open connections are not waited for | first 3, then 4 with the rewritten test (see "AI errors") |
| D3: the database is never given back to the other threads | 3 |
| D4: handed-out connections are not remembered | 2 |
| C1: the return code of the copy is ignored | 7 |
| C2: a copy stays in WAL mode | 3 |
| V1: the first 16 bytes are not checked | 4 |
| V2: no `integrity_check` | 1 |
| V3: the version is not checked | 1 |
| V4: missing tables are not noticed | 2 |
| V5: the structure of the tables is not compared | 5 |
| V6: unknown triggers are accepted | 2 |
| V7: broken references are accepted | 1 |
| V8: a file without an account is accepted | 1 |
| V9: delete rules are not compared | 1 |
| V10: UNIQUE rules are not compared | 1 |
| S1: the backup is a plain copy of the file | 2 |
| S2: a new backup is not checked | 1 |
| S3: the current database is accepted as target | 1 |
| S4: an existing file is replaced without permission | 1 |
| S5: a chosen file is not checked | 4 |
| S6: the current database is accepted as a backup | 1 |
| S7: `-wal` and `-journal` files next to the backup are ignored | 1 |
| S8: the read-only attribute is copied too | 1 |
| S9: no second check right before the replacement | 1 |
| S10: no logout after the restore | 3 |
| S11: the previous database is not kept | 6 |
| S12: the extra copy stays although the database was locked | 1 |
| S13: the private copy stays after a refusal | 5 |
| S14: an older backup does not get the one-account trigger | 1 |
| S15: a backup in WAL mode is not converted | 1 |
| S16: a failed replacement is ignored | 2 |
| T1: temporary files are never deleted | 20 |
| U1: the page is never marked as busy | 6 |
| U2: the answer to the restore question is ignored | 1 |
| U3: the answer to the replace question is ignored | 1 |
| U4: technical messages are shown | 1 |
| U5: no login screen after a restore | 1 |
| U6: the backup runs on the JavaFX thread | 1 |
| M1: the menu is not locked | 1 |

**Experiments outside the project (scratch databases only)**
- *Killed during a restore:* a small program called the real `BackupService.restore()` on a database of 1.5 MB (6,000 products) and was killed 40 times at different moments; 34 times SQLite's `-journal` or `-wal` file was still there. Each time the database opened with `integrity_check` ok and held either all old or all new records, never a mixture (default journal mode: 20 times old; WAL mode: 6 times old, 14 times new).
- *A real older version:* a database created by the code of commit `c561d8c` (Stage 2) was checked, backed up, changed and restored by the new code. Signing in worked afterwards, and the one-account trigger had been added.

**AI errors and problems found**
- A serious one, found when the assistant reviewed its own first version: SQLite opens a missing file as a new, empty database. If the private copy had been deleted while the question was open, for example by a clean-up tool, the restore would have replaced the store's data with an empty database. The copy is now checked again right before the replacement; `ifTheCheckedCopyIsGoneTheDatabaseIsNotEmptied` covers it.
- The first version of the page looked for an existing file and deleted the private copy on the JavaFX thread. Both moved to the worker thread.
- `Files.copy` also copied the read-only attribute of a write-protected backup; the private copy could then be neither changed nor deleted. Now only the content is copied.
- One test did not test what its name said. It wanted to show that a restore waits for an open connection of the app, but its connection also held a SQLite lock, so the restore waited because of the lock. D2 showed it: that test passed although the waiting was removed. (Three other tests failed.) It was rewritten with a connection that holds no lock and now fails with D2.
- Several mistakes in test drafts, none in the application: for example, a count that SQLite answered from the index that the test had just emptied, and a customer without the required phone.
- The first check with an older version used commit `7ed5075`, which had no login yet. It was repeated with `c561d8c`.

**Verification**
- Full Maven suite in a new clean copy of the final sources: **372 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS**. Maven compiled the 91 main and 41 test files itself. The suite had 288 tests before this stage. As in Stage 8, three test JVMs ran side by side; `pom.xml` was not changed.
- `scripts/build.ps1`: "Build OK", exit code 0, 136 class files and 15 FXML files.
- All 15 FXML files are loaded by the tests: 10 through the real navigation in `ScreensSmokeTest` (`settings.fxml` took the place of the placeholder), and the 5 dialogs in their own test classes.
- Compiler: no errors. The normal build reports one "unchecked" note, for the older `ProductFormDialogTest`. With all warnings switched on (`-Xlint:all`), the application code gives 24: 21 about serialization of exception classes, one of which is the new `InvalidDatabaseException`, and 3 about `App.java`, which this stage did not change. The new tests give 3, about connections that are held open on purpose.
- The real database was not opened by the assistant; only its file properties were read. When this stage began, its modification time was 2026-12-26 02:53:10, not the 2026-12-25 00:04:56 noted in Stage 8. The assistant ran no command between 02:50 and 15:18 (session transcript), so most likely the student started the app: its first start with the Stage 6 code adds the one-account trigger. At the end of this stage the time is still 02:53:10 and the size 65,536 bytes.
- `HEAD` is still `5b274da` and `origin/main` is still `2c4584a`. Nothing was staged, committed or pushed. `t --count HEAD` is untouched and untracked.

**Not verified (no manual GUI check was made)**
- The app was not started, and the system's file dialogs were never opened. The assistant drew the Settings page in two sizes, the restore question and the login notice into images without a window and looked at them; that does not replace a look at the real screen.
- Still to be checked by hand, best with a test database (`scripts\run.ps1 -Db <file>`): the page at different window sizes; a backup with the real save dialog; the question before an existing file is replaced; a cancelled restore; a wrong file; a complete restore with a new sign-in and readable phones; the kept `techmarket-before-restore-…` file.
- A power failure, a full disk and a USB drive removed while writing were not tried. The experiment above covers a killed process only.
- The time for a very large database was not measured.

**Known limitations**
- After a restore only the username and password of the backup are valid. If that password is forgotten, the way back is to close the app and put the kept `techmarket-before-restore-…` file in the place of `techmarket.db` by hand.
- Another TechMarket window that is still signed in during a restore keeps its old session and key. The question asks to close other windows, but nothing enforces it.
- The backup file is not encrypted as a whole (see "Security").
- A restore needs a signed-in administrator. If the current database cannot be opened at all, the file has to be replaced by hand.
- The app never deletes `techmarket-before-restore-…` files. After a crash or a power failure a `techmarket-….tmp` file (data folder) or `.part` file (backup folder) can be left; both can be deleted while the app is closed.
- CHECK rules, for example for the order status, are not compared. A database with an unknown trigger or broken references cannot be backed up in the app, because it could not be restored either.
- If another program switched the current database to WAL mode *and* the backup has another page size, SQLite refuses the replacement; nothing is changed. TechMarket's own databases all have the same page size.
- The last backup is shown only until the app is closed. There are no automatic backups; Prompt 16 did not ask for them.
- Windows asks before a file is replaced, and then the app asks again. The second question is needed for a name typed without `.db`.

---

## Stage 10 — Project documentation (brief section 11, part of brief Phase 8)

**Prompt 18** (Claude Opus 5.6, 2026-12-26 17:06). Documentation only, no new features. The prompt asked the assistant to inspect the project first and to document only what the source code confirms; to write `README.md` with 17 listed topics; to make a user guide as a PDF of 5–10 pages with screenshots from the real application only; and to explain correctly the AES-GCM encryption of contact fields, the PBKDF2 password hashing, the unencrypted backup file, what a restore replaces, and the database location. No real user data, passwords, keys or personal paths may appear. The pasted text ends in the middle of section 5 ("AI_LOG.md"), so any later requirements are unknown to the assistant. This section follows the rules of the earlier prompts instead.

**What the assistant did**

| File | Content |
|---|---|
| `README.md` (new) | Overview, features, technologies, installation, build and run with and without Maven, sign-in, modules, reports, backup and restore, database, architecture, security, tests, known limitations, troubleshooting, author |
| `docs/TechMarket_User_Guide.pdf` (new) | User guide, 10 pages |
| `docs/images/dashboard.png` (new) | The dashboard picture in the README |
| `AI_LOG.md` | This section, the timeline, the header and the open items |

No source file, script, test, `pom.xml` or `.gitignore` was changed, and no dependency was added.

**How the pictures and the PDF were made**
- A small program outside the project loaded the real FXML screens and dialogs, with the real CSS and controllers, from a temporary database and drew them into images without a window. The data is invented ("Demo Customer One", `example.com` addresses). The guide says this on its first page. Some pictures are cropped; none were painted over or put together.
- The guide was written as an HTML page and printed to PDF with Chrome. The HTML page and the program are not part of the project.

**Verification**
- *Installation steps:* in a new clone of the GitHub repository (`07be77f`), `setup-libs.ps1` downloaded the 5 libraries, `build.ps1` ended with "Build OK", and `mvn test` gave **372 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS** in 1 min 32 s. The command for one test class was run too (`ReportServiceTest`, 13 tests, no failures).
- *Starting the application:* `run.ps1 -Db <file>` and `mvn javafx:run` each opened the application window, with a temporary database. In a folder with a Cyrillic name `run.ps1` worked, and `mvn javafx:run` failed with `InvalidPathException`; the README and the guide say so. The windows were only opened and closed again; nothing was clicked.
- *Facts:* limits, iterations, key sizes, table names and the database path were compared with the source code.
- *README:* all links to files and all anchors have a target.
- *PDF:* all 10 pages were drawn into images and looked at. No text is cut off, no page is empty, and the page numbers are right. A search of the text of both documents found no personal path and no email address of the student.
- The real database was not opened; its modification time (2026-12-26 02:53:10) and its size (65,536 bytes) are unchanged.

**AI errors and problems found**
- The first pictures of the dialogs had collapsed tables and a cut-off question, because the size was set before the CSS was applied. They were drawn again.
- In the first PDF draft, a picture on page 3 ran off the page, a note on page 7 overlapped the footer, and two pictures ended in the middle of a table row. All were corrected.
- The first draft of the README named Windows versions that nobody had tested. It now says that only Windows 11 was tested.
- *Found in the application, not changed because this stage is documentation only:* the "Top 5" tables on the Reports page are high enough for four rows, so the fifth must be scrolled to. Both documents mention it.

**Differences from the brief, listed as limitations in the README**
- There is no Windows installer (jpackage) yet. The README therefore has no instructions for building one, which the brief asks for.
- Reports do not show best-selling categories or the inventory value.

**Not verified**
- The commands were tried on this computer only, with JDK 25 and Maven already installed; not on a clean Windows installation.
- The steps in the guide were written from the source code and the drawn screens. Nobody has followed them by hand in the running application yet.

**Commit:** Prompt 19 (2026-12-26 17:19) allowed one local commit with the four files above, without a push. Before the commit the assistant checked the page count of the PDF, the links in the README and the list of staged files. The tests were not run again, because no source code had changed.

---

## Stage 11 — Windows installer (brief section 13, part of brief Phase 8)

**Prompt 20** (Claude Opus 5.6, 2026-12-26 17:22). Create a repeatable Windows installer (`.exe`) with its own Java runtime, a Start menu shortcut and, if possible, a desktop shortcut; keep the data outside the installation folder; use an existing icon but invent none; write a packaging script; test installation, start, shortcuts and uninstallation; never use the real database; update README and this log; no commit or push.

**Prompt 21** (17:46). Continue after the incident described below, with stricter rules: work only with a process that the assistant started itself and identified by its PID, never find a window by its title only, check the path of the temporary database before every test. A short message at 17:52 (Russian) repeated these rules and said that TechMarket was closed.

**What the assistant did**

| File | Content |
|---|---|
| `scripts/package.ps1` (new) | Compiles with `build.ps1` and creates `dist\TechMarket-<version>.exe` with `jpackage`; stops with a message if a step fails |
| `scripts/setup-wix.ps1` (new) | Downloads WiX Toolset 3.14.1, which `jpackage` needs, into `tools\wix314` and checks its SHA-256 checksum |
| `.gitignore` | `dist/` and `tools/` added |
| `README.md` | Installation with the installer, update, uninstallation, building the installer, limitations, troubleshooting |
| `AI_LOG.md` | This section, the timeline, the header and the open items |

No Java source, test, FXML, CSS or `pom.xml` was changed, and no dependency was added.

**Decisions**
- *`jpackage` with a `jlink` runtime.* The application and all its libraries are real Java modules, so the runtime holds only the modules that are needed. The SQLite libraries for Linux, macOS, FreeBSD and Android are left out. Installer 34.5 MB, installed 97 MB.
- *Installation for the current Windows user,* in `%LOCALAPPDATA%\TechMarket`, without administrator rights.
- *No choice of the installation folder.* The first build offered it. A test showed that uninstalling deletes the whole folder, including files that TechMarket did not put there. Someone who had chosen "Documents" would have lost everything in it. The option was removed.
- *Packaging in a temporary folder with Latin letters,* because Java tools cannot handle the Cyrillic name of the project folder.
- *Standard `jpackage` icon.* The project has no icon file. `-Icon` accepts one later.
- The checksum of WiX was compared with the values published in two other projects (Scoop and Tauri), because its programs have no digital signature.

**Incident: a test changed the student's real database**
- *What happened:* the assistant tested the installed application with a script that pressed buttons through Windows UI Automation. The script looked for a window with the title "TechMarket". Its own test copy used a temporary database, but the student had most likely opened TechMarket from the new shortcut at the same time. At 17:36:54 the script filled in the customer form in the wrong window, and the customer "Demo Customer One" (invented data) was saved in the **real** database `~/.techmarket/techmarket.db`. The script also opened the form for a new category there but did not save one. This broke the student's rule never to use the real database.
- *Warning signs that the assistant missed:* the first installer wizard moved on although the script had pressed nothing, and a list of the Orders page was open that the script had never opened. The assistant noticed both, but wrote to the student that this was safe because the window used only the test database. That was wrong; it had not checked which process the window belonged to.
- *How it was found:* by the changed modification time of the real database. The temporary database contained no customer. The assistant stopped all tests and reported it.
- *Clean-up:* the student deleted the customer by hand in the application. At 17:52, with the student's permission, the assistant checked this read-only: the bytes of the file were read into memory, and only the number of customers with that name was queried. It was 0, and the file did not change.
- *New rules for such tests:* the script starts the process itself, keeps its PID and start time, and asks the running JVM (`jcmd`) for its database path before every button. It stops if the path is not the temporary one, if another TechMarket is running, or if the real database file has changed.

**Verification** (all after Prompt 21, unless noted; temporary databases only)
- *Tests:* full Maven suite in a clean copy: **372 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS**, run twice after Prompt 21. The suite does not test the installer.
- *Build:* `package.ps1` succeeded from the Cyrillic path and from an ASCII path, with an icon, another work folder and another output folder. It gave clear messages for missing WiX (before Prompt 21), a wrong JDK folder (before Prompt 21) and a missing icon file.
- *Installation of 1.0.0* through the real wizard: one entry in the list of installed apps, version and folder correct. With the desktop shortcut switched off, only the Start menu shortcut was created. That the default settings create both had been seen before Prompt 21: in a silent installation, and in a wizard run in which most likely the student pressed the buttons.
- *Update 1.0.0 → 1.0.1* through the real wizard (1.0.1 was a test build from a copy with another version number): one entry, version 1.0.1, both shortcuts still there. The customer (with phone and address), the order and the product in the temporary database were still shown correctly; the category was not looked at again.
- *Start* from the program file and from the Start menu shortcut, with no Java on `PATH`. The process used the Java runtime inside the installation folder.
- *Use of the installed application:* registration, sign-in, a category, a customer, a product and an order (stock 10 → 9); after the update, cancelling the order (stock back to 10). Dashboard and Reports showed the right figures. On the Settings page a backup was created through the real save dialog of Windows. In the temporary database and in the backup the customer's phone and address could not be found as plain text; the name could, as documented.
- *Uninstallation* of 1.0.1 and of the final 1.0.0, silently through Windows Installer: program folder, shortcuts and list entry were gone. Desktop, Start menu, `%LOCALAPPDATA%` and `~/.techmarket` lost nothing else. The checksum of the real database was the same before and after; for this, the bytes of the file were read, but it was not opened as a database.
- The file `dist\TechMarket-1.0.0.exe` is the one that was tested last. After the tests TechMarket is not installed on this computer.

**AI errors and problems found**
- The incident above.
- A press on a button that opens a dialog blocked the test script; the test copy had to be restarted. Buttons are now pressed with a message to the window.
- In the save dialog the path set by the script was ignored, and the *test* backup was saved in the folder that Windows had suggested (`Network Shortcuts` in the user profile). The assistant checked that the file held only test data and moved it to its temporary folder. TechMarket itself does not suggest a folder; a fixed start folder such as Documents would be a possible improvement.
- A first silent installation hung because the test path contained a space.

**Not verified**
- A computer without Java, which the brief asks for. Java is installed here; it was only taken out of `PATH`.
- Windows 10, and other computers in general.
- The SmartScreen warning for the unsigned file, and uninstalling through the Windows Settings page.
- Installing, updating or uninstalling while TechMarket is running.
- A restore in the installed application. It is covered by the automated tests only.

**Follow-up: user guide (Prompt 22, 2026-12-26 18:09, Russian).** The student asked for the PDF guide to be brought in line with the installer, without changes to the application, without UI automation, commit or push.
- The guide was updated from its HTML source and printed again with Chrome; it still has 10 pages. Page 2 is new: installation, shortcuts, first start, update, uninstallation, and the two folders for program and data. Smaller changes on the cover and on pages 3, 9 and 10; the commands for starting from the source code were replaced by a reference to the README. Pages 4 to 8 and all pictures are unchanged. There is no picture of the installer, because none was taken.
- The sentence in the README that called the guide out of date was removed.
- Checked: all pages looked at as images, nothing cut off or overlapping, table of contents and page numbers right, no personal path in the text. The names of the wizard's buttons and check boxes come from the recorded installer test. The way through the Windows Settings page was not tried out.
- The tests were not run again, because no source code had changed.

**Commit:** with Stage 12, after Prompt 25 (see there).

---

## Stage 12 — Source of the user guide (part of brief Phase 8)

**Prompt 23** (Claude Opus 5.6, 2026-12-26 18:15, Russian). The student asked for the source of the PDF guide to be kept in the repository, with a build script, without changes to the application, commit or push.
- New folder `docs/guide-src/`: `user-guide.html`, the 12 pictures that the guide uses, `build-guide.ps1` and a short `README.md`. The project README has a new section "User guide".
- The text and layout of the HTML file are those of the last printed version; only the picture folder was renamed and the built-in layout check rewritten. The assistant's old build script was not taken over, because it contained paths of a temporary folder; `build-guide.ps1` is new. It replaces the PDF only if no text is cut off, no picture is missing and the number of pages is right.
- Checked: the PDF was rebuilt with the new script from the project folder with the Cyrillic name. It has 10 pages; compared with the version before, no pixel (at 110 dpi) and no text differs. In a copy outside the project the script stopped, as intended, for a missing picture and for text that did not fit, and it reported a missing Chrome.
- Not checked: other computers, and other versions of Chrome. The application was not started and the tests were not run, because no source code had changed.

**Audit before the commits (Prompt 24, 18:20, Russian).** The student asked for a check of all changes of Stage 11 and Stage 12 without changing anything.
- A copy with only the files meant for the commits was made outside the project, with Windows line endings as after a checkout. There the libraries and WiX were downloaded, the installer was built (with `-Verbose` and `-WixDir`, which had not been tried before), and the guide was rebuilt without a visible difference. The full test suite passed: 372 tests, 0 failures, 0 errors, 0 skipped. The application was not started.
- The audit found no blocking problem, but inaccurate statements of the assistant in this file: the read-only accesses to the real database were not all mentioned, an installation test was listed in the wrong order, and "all records" after the update claimed more than had been seen. They were corrected after Prompt 25, and this part was given its own stage number.

**Commits and push (Prompt 25, 18:28, Russian).** The student allowed exactly three commits and a push to `origin main`, without force: `9f6090e` "Add Windows installer build scripts", `966d982` "Update user guide for the installer and add its source", and "Document installer and guide build", the commit that adds this sentence.

---

## Stage 13 — Reports completed (brief Phase 5, "Reports")

**Prompt 26** (Claude Opus 5.6, 2026-12-26 18:33, Russian). Complete the Reports page as the brief asks: add best-selling categories and the inventory value, check whether a low-stock report exists, keep the design, cut off no table and hide no important value, add automated tests and run the full suite. Never use the real database, leave the installer alone unless necessary, no commit or push; recommend one commit message.

**What was there before**

| Item of the brief | Before this stage | Now |
|---|---|---|
| Total sales | "Revenue" card of the chosen period | unchanged |
| Sales by month | monthly revenue on the Dashboard, and on the Reports page with *All time* | unchanged |
| Most popular products | "Top 5 Products" | all five rows visible |
| Best-selling categories | missing | new table |
| Inventory value | missing | new card |
| Low-stock report | incomplete: the Dashboard lists only the first 6 products | new table with every such product |

**What the assistant did**
- `ReportDao`: two new queries. The categories come from `order_items JOIN orders JOIN products JOIN categories`, only `COMPLETED` orders of the period, ordered by units, then revenue. The inventory value is the sum of price × quantity in whole cents, zero for an empty store. All figures of the page are still read in one transaction.
- The low-stock query was not written a second time: `DashboardDao` and `ReportDao` now share one method, with and without a limit.
- New records `TopCategory` and `Inventory`; `SalesReport` carries both. `LowStockItem` got a status, and the Products page and the Reports page share the colours of the stock badge.
- `reports.fxml`: "Best-Selling Categories", then a section "Inventory" with three cards (value, units in stock, low-stock products) and the "Low-Stock Report". The inventory does not depend on the period, and the page says so. No CSS was changed.
- README, and page 8 of the user guide (new picture and text; the other nine pages are the same as before).

**Decisions**
- An order line does not store a category. If a product is moved to another category, its earlier sales move with it. This is written in the README; changing it would need another database schema.
- The low-stock table grows to ten rows. With more products it is scrolled, and the line above it says how many there are.

**Problems found while checking the pages**
- The page was drawn into images without opening a window, from temporary databases: an empty store, ordinary data, and 17 low-stock products with very large amounts; each at the normal window width and at the smallest one.
- The assistant's first table height was wrong: a row is 44 pixels high, not 42, so the last row was cut off.
- At the smallest window width the *existing* "Top 5" tables cut off amounts ("$1,07..."), and a large amount did not fit on a card. The columns and cards for money now have a minimum width. Long names can be cut off there instead; they are shown in full when the mouse is held over them. Amounts of nine digits and more can still be cut off in the "Top 5" tables.
- The assistant first wrote its own table cell for that tooltip, then found that `TableCells.optionalText()` already does this, and used it instead.

**Verification** (temporary databases only)
- *Tests:* 14 new ones, 386 in total: several categories, an empty database, products without orders, sold-out products, different prices and quantities, the largest price and quantity of the product form, cancelled and pending orders, the limits of the period, a product moved to another category, products exactly at their minimum, all rows visible, and the error state of the page.
- *Full suite* on the final code in clean copies, in two parts run at the same time: **110 + 276 = 386 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS** in both. `scripts\build.ps1`: "Build OK".
- *Seven deliberate errors* in copies of the code (for example counting all orders, ignoring the period, `<` instead of `<=`, no rounding to cents, a table that is too low): each was found by the test written for it.
- The size and modification time of the real database file were the same before and after.

**Not verified in this stage** (done afterwards, see the follow-up)
- The new page in the running application, and an installer that contains it.

**Follow-up: new installer and check of the application (Prompt 27, 2026-12-26 18:52, Russian).** The student asked for the installer to be built again, for a check of the Reports page with a temporary database only, and for a final check of tests and documents; no commit or push.
- *Installer:* built with `scripts\package.ps1`, which was not changed, and WiX from `tools\wix314`. Result: `dist\TechMarket-1.0.0.exe`, 36,131,328 bytes, SHA-256 `B1CAE2ACFD5FAC18051EFAEFA413DE48CC9546BF7694E51AC765966B5588DB87`. It replaces the installer of Stage 11.
- *Content:* the package was unpacked into a temporary folder, without installing it. It contains the Java runtime 25.0.4.1. The code of all 138 classes, the 15 FXML files and the style sheet are the same as in the present sources. The old installer, checked in the same way, does not contain the new reports.
- *Application:* the program unpacked from this installer was started twice, on an empty and on a filled temporary database. Before every button the script checked the process number, its start time, the database path reported by the running program and the file properties of the real database.
  - Empty database: registration, sign-in, and Reports for all five periods. All figures were zero, and the texts for empty tables were shown.
  - Filled database (58 orders): for all five periods the order counts, revenue, best-selling categories, inventory value and low-stock list were the same as the figures that a separate small program had worked out from the raw rows. As a control, the page for *Today* was compared with the figures for *All time*; the differences were found.
  - One order of $806.90 was cancelled in the application. Revenue and category figures went down, the inventory value went up by $806.90, and one product left the low-stock list. This again matched the figures of the separate program.
  - Pictures of the test window were looked at; nothing was cut off.
- *Tests:* full suite in clean copies, in two parts: 110 + 276 = 386 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS in both.
- The real database file had the same size and modification time before and after.
- *Not verified:* installing, updating and uninstalling with this new file (tested in Stage 11 with the file before it; the packaging script is the same), a computer without Java, and Windows 10.

---

## Stage 14 — Dark Enterprise design and seven languages (version 1.1.0)

Stage 14 is not part of the 8 phases of the brief. The student asked for it after Stage 13 (Prompt 28): a new dark design for the whole application and seven languages, without rewriting the application, without changing the database schema and without new dependencies. The assistant (Claude Opus 5.6) first wrote only a plan; the student approved it with "да" (yes) and then approved every step separately.

| Step | Content | Prompt that started it | Commit |
|---|---|---|---|
| 1 | Dark theme, base for translated texts | 29 (approval), 30 (extra check before the commit) | `69cc514` |
| 2 | All screens and dialogs redesigned | 31 | `e06b427` |
| 3 | Seven languages and their selector | 32 | `fd29adb` |
| 4 | Check of everything in all languages | 33 | `15abe9e` |
| 5 | Installer 1.1.0, README, user guide, this file | 34 | the commit that contains this text (Prompt 35) |

**Decisions** (proposed in the plan, approved by the student)
- The first start uses the language of Windows if it is one of the seven, and English otherwise.
- Prices stay in US dollars with `$`; only the separators follow the language.
- The version becomes 1.1.0, so that Windows sees the new installer as an update.
- Text on orange buttons is dark, not white: white on #FF8A00 has a contrast of only 2.4:1, #121212 has 7.9:1.

### Step 1 — Theme and base for translations
- All colours of `app.css` became variables with the student's palette. Tables, lists, tooltips, dialogs and window frames are dark.
- New class `Messages` and the first text file, `messages_en.properties`. Three places that would have broken in another language were changed: `RegisterController` recognised an error by its English text, the dialog buttons were constants, and some sentences were put together from parts.
- *Extra check (Prompt 30):* 195 pictures of all screens and dialogs in two window sizes, and 82 actions in the real window. The assistant's own theme had four faults, all corrected: button borders and the "Low stock" badge disappeared in a selected row, one border was too pale, and typed text was pure white instead of #F5F5F5.

### Step 2 — Screens
- Sidebar with icons, split sign-in and registration screens, cards that move to the next row instead of shrinking, icon buttons in tables, a summary panel in the order dialogs, all texts moved to the text file.
- An old fault was corrected: the message "The stock changed…" in the product form was cut off, so the user could not read what to do.
- *Cut texts* in 195 pictures: 4 (1240×780) and 183 (1000×650) before this step, 0 after it.

### Step 3 — Languages
- Russian, Kyrgyz, English, German, Chinese, Turkish and Kazakh, chosen in Settings, on the sign-in screen and at registration. The screen changes at once, and the choice is kept in `settings.properties` next to the database. A damaged file does not stop the application.
- Dates and numbers follow the language. The data in the database keeps its form (`YYYY-MM-DD`, cents).
- *Found while checking:* at a screen scale of 150 % the text of question windows was cut off in Chinese; a search hint did not fit in Kyrgyz and Kazakh. Both were corrected.

### Step 4 — General check
- **The window did not fit on the student's screen.** At a scale of 150 % its title bar was above the upper edge and "Logout" was half behind the taskbar. This had been so since the first version. The window is now never larger than the free part of the screen (`App.java`, new `AppTest`).
- The assistant read all its translations again and corrected wrong or unnatural ones, for example a Russian heading that meant "Your order" although the administrator looks at other people's orders.
- One run of the check for cut texts used the wrong window height because of a mistake in the script. It was noticed from the size of the pictures, corrected and repeated.
- *Every function in each language:* 202 comparisons per language, no difference. Cut texts: 0 in the size of the student's screen (all languages) and at 1000×650 (Russian, Kyrgyz, Kazakh, German, Turkish). Databases of three older versions open unchanged. A large shop (2,000 products, 10,000 orders) opens its pages in 0.2 to 0.7 seconds; this and the old databases were checked before the last corrections of texts.

### Step 5 — Installer, repository, user guide (Prompt 34)

**Installer**
- `package.ps1`: the module `jdk.localedata` was missing from the Java runtime, so dates and numbers would have stayed English in the installed application. It is now added with only the languages of the text files.
- Result: `dist\TechMarket-1.1.0.exe`, 36,807,168 bytes, SHA-256 `6B90E84EBF1B9C95BE3015FE35FE0C0B0FCCDC099DAE135AA13E0D90A52C1B9C`.
- *How it was tested:* the student has TechMarket 1.0.0 installed on this computer. That installation was not touched. Two test installers with another name and other ids were built from the same program files, one from the code of 1.0.0 (`cc6f812`) and one from 1.1.0. They shared component ids with the student's installation at first, so uninstalling the test could have damaged it; this was noticed before anything was installed, and the ids were replaced.
- *Installation of 1.0.0* with the wizard: one entry in Windows, both shortcuts. It started with no Java on `PATH`; the loaded `jvm.dll` was the one from the installation folder. An account, a category, a product, a customer and an order were entered.
- *Update to 1.1.0* with the wizard: still one entry, now 1.1.0; the database file was the same byte for byte. The old data was shown and decrypted.
- *Main functions in the installed 1.1.0:* first start in the language of Windows, another language chosen with the mouse and kept after a restart, a new order, its cancellation, the figures of the reports, and **backup and restore through the real Windows dialogs**, which had been open since Stage 9. Phone number and address were not readable in the database or the backup. All seven languages showed the right dates and amounts on the Orders page.
- *Uninstallation* (with `msiexec`, not from the Settings of Windows): program, shortcuts and entry were gone, the database was kept, and the student's own installation was unchanged.
- *The final file itself* was opened: its wizard starts, and it was cancelled there. The program unpacked from it started with a copy of the old test database and reported version 1.1.0.

**Repository**
- No `target/`, database, log, library, installer or key file is tracked, now or anywhere in the history; no password, token, private key or personal path was found in the texts.
- README: version, languages, new limitations, number of tests. All links were checked. The commands of the README were run in a new copy of the project outside its folder: `setup-libs.ps1`, `setup-wix.ps1`, `build.ps1`, `package.ps1` (an installer of the same size) and `run.ps1 -Db` with a temporary database.

**User guide**
- Ten pages again, with new pictures of version 1.1.0 (invented data, temporary database) and new parts: choice of the language, forgotten password, more common problems.
- The way out of a forgotten password was tried with a temporary database before it was described: rename the file, create a new account, later restore the renamed file and sign in with the old password. The encrypted data was readable again.
- The first version of the new layout was too long on two pages. `build-guide.ps1` refused it and kept the old PDF. All pages of the final PDF were looked at as pictures.

**Tests of Stage 14:** 154 new ones, 540 in total. They compare the keys and placeholders of all text files, open every screen and dialog, look for cut and untranslated texts, and check contrast, plural forms, dates and numbers. Full suite on the final code of version 1.1.0 in clean copies, in three parts run at the same time: **134 + 386 + 20 = 540 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS** in all three. Deliberate errors in copies of the code were found by the tests in every step; in step 2 the tests had to be made stricter for two of them first.

**Data safety:** all checks used temporary databases. Before every action in a real window the scripts checked the process number and the database path. The real database had the same size and modification time at the end as at the start.

**Not verified**
- The final `TechMarket-1.1.0.exe` was not installed over the student's own 1.0.0.
- A computer that has no Java at all. On this computer Java was removed only from `PATH`, and the loaded files were checked.
- Windows 10: no such computer was available.
- The SmartScreen warning, and uninstalling from the Settings of Windows.
- The translations: they were written by the assistant. A native speaker should read them, above all Kyrgyz and Kazakh.

---

## Open items (as of 2026-12-27)

- Every menu item opens a real page now: Orders was built in Stage 7, Reports in Stage 8, and Settings with backup and restore in Stage 9. README.md and the user guide were written in Stage 10, the Windows installer in Stage 11.
- **The installer still needs a test on a Windows computer without Java,** as the brief asks (see Stage 14, "Not verified").
- **A native speaker should read the translations,** above all Kyrgyz and Kazakh (see Stage 14).
- The window for choosing a backup file belongs to Windows and stays in its language. Amounts from tens of millions of dollars can be cut off in the narrow tables of the Reports page.
- Reports: the two missing items of the brief were added in Stage 13, and the installer in `dist` was built again with them.
- Backup and restore were checked in the installed application, through the real Windows dialogs, in Stage 14.
- **The product form's stock check (Prompt 12)** protects only the stock; two copies of the app editing a product's name or price at the same time still keep the later save (see Stage 7, "Follow-up").
- **Customer encryption with several accounts: resolved in Stage 6 by one administrator account** (the student chose fix (b); fix (a) was envelope encryption).
  - A database created before Stage 6 can still have several accounts. They are kept, the login screen warns about them, and Stage 6 describes a safe way to fix this by hand.
  - Still open: a password change, which the app does not have yet, gives a new key, so it would have to re-encrypt the customers' phones and addresses.
- **The trigger can be removed** by anyone who can write to the database file; the app creates it again at its next start (see Stage 6).
- Six older test classes still run their fixed test SQL (inserting or reading test data) through a plain `Statement`; none of it takes user input. The application code and the Stage 5 to Stage 9 tests use PreparedStatement everywhere. Whether the older test code should follow the same rule is the student's decision.
- The `products` table has a `sku` column (UNIQUE) that the Products module does not use. Whether to keep or remove it is the student's decision.
- Unanswered suggestions: rename the project folder to an ASCII name; add the Maven Wrapper; confirm the git name and email used for commits.
- Another program, almost certainly VS Code's Java extension, compiles into `target/classes`, the folder that Maven uses, so `mvn test` may run classes compiled by the IDE. For a definitive result, run the tests with VS Code closed or in a clean copy of the sources.
- The student added a GitHub remote, `origin`, and pushed `main` up to `d206bad`. Stage 5 (`d047c1d`) and Stage 6 (`e30d6a0`) were pushed to GitHub on 2026-12-25 at 19:44 with the student's permission (Prompt 9). After that push, GitHub `main` pointed to `e30d6a0`, and `HEAD` matched `origin/main`. The commit `2c4584a`, this log after that push, was pushed on 2026-12-25 at 19:51 with the student's permission (Prompt 10); after it, `HEAD` and `origin/main` both pointed to `2c4584a`. Stage 7 and the Prompt 12 fix were committed locally as `5b274da` on 2026-12-26 at 02:16 (Prompt 13) and Stages 8 and 9 as `07be77f` at 17:02 (Prompt 17). The student pushed both, and later `a2c9118` (Stage 10); at the start of Stage 11 GitHub `main` pointed to `a2c9118`, the same commit as `HEAD`. The untracked file `t --count HEAD`, which the assistant did not create, is left alone and is not part of any commit.
- History before Stage 13: 24 commits on 3 calendar days (2026-12-24, 2026-12-25 and 2026-12-26), including the three commits for Stage 11 and Stage 12. The first 21, up to `a2c9118`, were on GitHub before Prompt 25; the last three were pushed after Prompt 25. Stage 13 is number 25. The commit for Stage 14, step 5, is number 30, on the fourth calendar day (2026-12-27); Prompt 35 allowed the push of it and of the five commits before it. The brief requires at least 30 commits on at least 10 different days, which depends on real work on later days. Commit dates have not been backdated and will not be.
