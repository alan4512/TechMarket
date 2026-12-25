# AI Log — TechMarket

This file records how AI assistance was used to build TechMarket, as the capstone brief requires: the prompts, the changes that were accepted, the suggestions that were rejected, and how the work was verified.

- **Assistant:** Claude Code (VS Code extension) on Windows 11. The assistant read and wrote the project files and ran commands (Maven, javac/java, git) on the student's computer.
- **Models:** Claude Sonnet 5.5 from the start of the session until 2026-12-24 23:54. After that, Claude Opus 5.5: the student switched models with `/model opus` during Stage 2.
- **Sources for this log:** the Claude Code session transcript and `git log`. All times are local (UTC+6). The prompts are summarised; short quotes are marked.
- **Commits:** every commit up to `d206bad` (Stage 4) was made by the assistant, with the student's existing git identity, at the time the work was done. Each commit message ends with a `Co-Authored-By` line that names the Claude model. Since Prompt 5 the assistant makes a commit or a push only with the student's explicit permission, so the Stage 5 changes were left uncommitted when this log was updated.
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

**Commits:** none. As the prompt requires, the Stage 5 changes were left uncommitted, and the assistant asked the student for permission at the end of the stage.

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

**Student's response:** pending.

---

## Open items (as of 2026-12-25)

- The Orders, Reports and Settings menu items still open a placeholder page. Backup/restore, README.md and the jpackage installer are not done yet.
- **Customer encryption with several accounts.** Each account has its own key, so phones and addresses can be read only by the account that saved them (see Stage 5). A password change, which the app does not have yet, would have the same effect. Two possible fixes; the choice is the student's:
  - **(a) Envelope encryption:** one random data key encrypts the customer data. Each account stores that data key only in encrypted form, wrapped with the key derived from its own password. This needs a new column in the `users` table, and a new account would have to be created by a signed-in user, who can hand over the data key. A password change then only re-wraps the data key.
  - **(b) One account only:** allow registration only on the first run, and remove "Create one" from the login screen.
- Six older test classes still run their fixed test SQL (inserting or reading test data) through a plain `Statement`; none of it takes user input. The application code and the Stage 5 tests use PreparedStatement everywhere. Whether the older test code should follow the same rule is the student's decision.
- The `products` table has a `sku` column (UNIQUE) that the Products module does not use. Whether to keep or remove it is the student's decision.
- Unanswered suggestions: rename the project folder to an ASCII name; add the Maven Wrapper; confirm the git name and email used for commits.
- Another program, almost certainly VS Code's Java extension, compiles into `target/classes`, the folder that Maven uses, so `mvn test` may run classes compiled by the IDE. For a definitive result, run the tests with VS Code closed or in a clean copy of the sources.
- The student added a GitHub remote, `origin`, and pushed `main` up to `d206bad`. The Stage 5 changes are not committed yet; the assistant asked the student for permission.
- History so far: 15 commits on 2 calendar days (2026-12-24 and 2026-12-25). The brief requires at least 30 commits on at least 10 different days, which depends on real work on later days. Commit dates have not been backdated and will not be.
