# AI Log — TechMarket

This file records how AI assistance was used to build TechMarket, as the capstone brief requires: the prompts, the changes that were accepted, the suggestions that were rejected, and how the work was verified.

- **Assistant:** Claude Code (VS Code extension) on Windows 11. The assistant read and wrote the project files and ran commands (Maven, javac/java, git) on the student's computer.
- **Models:** Claude Sonnet 5.5 from the start of the session until 2026-12-24 23:54. After that, Claude Opus 5.5: the student switched models with `/model opus` during Stage 2.
- **Sources for this log:** the Claude Code session transcript and `git log`. All times are local (UTC+6). The prompts are summarised; short quotes are marked.
- **Commits:** every commit so far was made by the assistant, with the student's existing git identity, at the time the work was done. Each commit message ends with a `Co-Authored-By` line that names the Claude model.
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
| 2026-12-25 | The commit that adds this file |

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

**Student's response:** pending.

---

## Open items (as of 2026-12-25)

- The Categories, Customers, Orders, Reports and Settings menu items still open a placeholder page. Backup/restore, README.md and the jpackage installer are not done yet.
- AES-GCM encryption is implemented and unit-tested. It will first be used when the Customers module (phone and address) is built.
- The `products` table has a `sku` column (UNIQUE) that the Products module does not use. Whether to keep or remove it is the student's decision.
- Unanswered suggestions: rename the project folder to an ASCII name; add the Maven Wrapper; confirm the git name and email used for commits.
- No GitHub remote is configured yet; all commits are local.
- History so far: 11 commits on 2 calendar days (2026-12-24 and 2026-12-25). The brief requires at least 30 commits on at least 10 different days, which depends on real work on later days. Commit dates have not been backdated and will not be.
