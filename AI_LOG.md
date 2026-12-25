# AI Log — TechMarket

This file records how AI assistance was used to build TechMarket, as the capstone brief requires: the prompts, the changes that were accepted, the suggestions that were rejected, and how the work was verified.

- **Assistant:** Claude Code (VS Code extension) on Windows 11. The assistant read and wrote the project files and ran commands (Maven, javac/java, git) on the student's computer.
- **Models:** Claude Sonnet 5.5 from the start of the session until 2026-12-24 23:54. After that, Claude Opus 5.5: the student switched models with `/model opus` during Stage 2.
- **Sources for this log:** the Claude Code session transcript and `git log`. All times are local (UTC+6). The prompts are summarised; short quotes are marked.
- **Commits:** every commit was made by the assistant, with the student's existing git identity. Each commit message ends with a `Co-Authored-By` line that names the Claude model. Up to `d206bad` (Stage 4) the assistant committed right after the work. Since Prompt 5 it makes a commit or a push only with the student's explicit permission: Stage 5 and Stage 6 stayed uncommitted until Prompt 8 allowed two commits, `d047c1d` and `e30d6a0`; Prompt 9 then allowed the push, made on 2026-12-25 at 19:44. Commit dates are the real times of the commits; none were backdated.
- **Data safety:** the assistant never used the student's real database (`~/.techmarket/techmarket.db`). Every test and test run that needed a database used a temporary database file (JUnit temporary folders or scratch files outside the project).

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
- **Prompt 10** (in Russian; 2026-12-25 19:48) asked to record the push in this file, in a separate commit, and to push that commit.

---

## Open items (as of 2026-12-25)

- The Orders, Reports and Settings menu items still open a placeholder page. Backup/restore, README.md and the jpackage installer are not done yet.
- **Customer encryption with several accounts: resolved in Stage 6 by one administrator account** (the student chose fix (b); fix (a) was envelope encryption).
  - A database created before Stage 6 can still have several accounts. They are kept, the login screen warns about them, and Stage 6 describes a safe way to fix this by hand.
  - Still open: a password change, which the app does not have yet, gives a new key, so it would have to re-encrypt the customers' phones and addresses.
- **The trigger can be removed** by anyone who can write to the database file; the app creates it again at its next start (see Stage 6).
- Six older test classes still run their fixed test SQL (inserting or reading test data) through a plain `Statement`; none of it takes user input. The application code and the Stage 5 and Stage 6 tests use PreparedStatement everywhere. Whether the older test code should follow the same rule is the student's decision.
- The `products` table has a `sku` column (UNIQUE) that the Products module does not use. Whether to keep or remove it is the student's decision.
- Unanswered suggestions: rename the project folder to an ASCII name; add the Maven Wrapper; confirm the git name and email used for commits.
- Another program, almost certainly VS Code's Java extension, compiles into `target/classes`, the folder that Maven uses, so `mvn test` may run classes compiled by the IDE. For a definitive result, run the tests with VS Code closed or in a clean copy of the sources.
- The student added a GitHub remote, `origin`, and pushed `main` up to `d206bad`. Stage 5 (`d047c1d`) and Stage 6 (`e30d6a0`) were pushed to GitHub on 2026-12-25 at 19:44 with the student's permission (Prompt 9). After that push, GitHub `main` pointed to `e30d6a0`, and `HEAD` matched `origin/main`. The untracked file `t --count HEAD`, which the assistant did not create, is left alone and is not part of any commit.
- History so far: 18 commits on 2 calendar days (2026-12-24 and 2026-12-25), counting the commit that contains this text. The brief requires at least 30 commits on at least 10 different days, which depends on real work on later days. Commit dates have not been backdated and will not be.
