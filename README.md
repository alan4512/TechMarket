# TechMarket

TechMarket is a desktop application for managing an electronics store. One administrator keeps track of products, categories, customers, orders, stock and sales. All data stays on the computer, in a local SQLite database.

It was built as a Java Programming Language capstone project.

![TechMarket dashboard with demo data](docs/images/dashboard.png)

A step-by-step guide for users is in [docs/TechMarket_User_Guide.pdf](docs/TechMarket_User_Guide.pdf).

**Contents:** [Features](#main-features) · [Technologies](#technology-stack) · [Installation](#installation) · [Build and run](#build-and-run-on-windows) · [Build the installer](#build-the-windows-installer) · [Modules](#application-modules) · [Reports](#reports-and-statistics) · [Languages](#languages) · [Backup and restore](#backup-and-restore) · [Database](#database) · [Architecture](#architecture) · [Security](#security) · [Testing](#testing) · [User guide](#user-guide) · [Limitations](#known-limitations) · [Troubleshooting](#troubleshooting)

## Main features

- One administrator account, created at the first start; sign-in with a temporary lock after failed attempts.
- Dashboard with key figures, monthly revenue, low-stock products and recent orders.
- Products with prices, stock levels, search and a category filter.
- Categories with descriptions and product counts.
- Customers, whose phone numbers and addresses are stored encrypted.
- Orders with several products, automatic totals and automatic stock updates; cancelling an order returns its products to stock.
- Sales reports for five periods, with charts and rankings, the inventory value and a low-stock report.
- Backup of the whole database to one file, and a checked restore.
- Seven languages: English, Russian, Kyrgyz, Kazakh, Turkish, German and Chinese, with dates, numbers and amounts in the usual form of each language.
- One dark design for all screens and dialogs.

## Technology stack

| Technology | Version | Used for |
|---|---|---|
| Java | 25 LTS | Language and runtime |
| JavaFX (controls, FXML) | 27.0.1 | User interface |
| FXML and CSS | – | Screen layouts and styling |
| SQLite, through `org.xerial:sqlite-jdbc` | 3.51.2.0 | Local database and JDBC driver |
| JDBC | part of Java | Database access |
| JUnit Jupiter | 5.11.4 | Automated tests |
| Maven | 3.9 (3.9.11 was used) | Build, tests and launch |
| `jpackage` and `jlink`, WiX Toolset | part of JDK 25, 3.14.1 | Windows installer with its own Java runtime |
| Git and GitHub | – | Version control |

## Prerequisites

**To use the installed application:** Windows 11, 64-bit. Java is not needed; the installer brings its own runtime. The installer does not refuse Windows 10, but TechMarket was not tested there.

**To build or run it from the source code:**

- Windows 11, 64-bit. Other versions of Windows were not tested.
- **JDK 25.** `java -version` and `javac -version` must both show 25.
- Git, to download the project (or use *Code → Download ZIP* on GitHub).
- Maven 3.9 or later. It is needed for the tests; the application itself can also be built and started without Maven.
- An internet connection for the first build, which downloads the libraries, and for the first installer build, which downloads WiX.

## Installation

### With the installer

The installer `TechMarket-1.1.0.exe` is not stored in the repository. [Build it](#build-the-windows-installer) first; it can then be copied to other computers.

1. Start `TechMarket-1.1.0.exe`. The file has no digital signature, so Windows may show a SmartScreen warning. Continue (*More info → Run anyway*) only if the file comes from a source you trust.
2. Choose whether to create a desktop shortcut and a Start menu shortcut. Both are selected.
3. Click **Install**, then **Finish**, and open TechMarket from a shortcut.

TechMarket is installed for the current Windows user in `%LOCALAPPDATA%\TechMarket`; administrator rights are not needed. The data is stored somewhere else, in `%USERPROFILE%\.techmarket` (see [Database](#database)).

**Update:** make a backup, close TechMarket and run the installer of the newer version. It replaces the old one and keeps the data. After an update from 1.0.0, the first start uses the language of Windows (see [Languages](#languages)).

**Uninstall:** close TechMarket, then open Windows *Settings → Apps → Installed apps → TechMarket → Uninstall*. This removes the program and its shortcuts. The database stays in `%USERPROFILE%\.techmarket`; delete that folder yourself only if you no longer need the data.

> **Do not keep your own files, such as backups, in `%LOCALAPPDATA%\TechMarket`.** Uninstalling deletes that folder with everything in it.

### From the source code

```powershell
git clone https://github.com/alan4512/TechMarket.git
cd TechMarket
```

Choose a folder whose path contains only Latin letters, digits and simple punctuation, for example `C:\Projects`. `mvn javafx:run` fails in a folder with other characters (see [Troubleshooting](#troubleshooting)).

## Build and run on Windows

Run all commands in PowerShell in the project folder.

### With Maven

```powershell
mvn javafx:run
```

Maven downloads the libraries, compiles the project and opens the application.

### Without Maven

```powershell
# Once: download the JavaFX and SQLite libraries to lib\
powershell -ExecutionPolicy Bypass -File scripts\setup-libs.ps1

# Compile to out\classes
powershell -ExecutionPolicy Bypass -File scripts\build.ps1

# Start the application
powershell -ExecutionPolicy Bypass -File scripts\run.ps1
```

`run.ps1` compiles only if there is no build yet. After changing the source code, run `build.ps1` again first.

### With a separate test database

This leaves the normal database alone and is the safest way to try things out:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\run.ps1 -Db C:\Temp\techmarket-test\test.db
```

The folder and the database are created if they do not exist. The option sets the Java system property `techmarket.db`.

## Build the Windows installer

This needs JDK 25, but not Maven. Run the commands in PowerShell in the project folder:

```powershell
# Once: download the JavaFX and SQLite libraries, and WiX, which jpackage needs
powershell -ExecutionPolicy Bypass -File scripts\setup-libs.ps1
powershell -ExecutionPolicy Bypass -File scripts\setup-wix.ps1

# Compile the application and create the installer (about one minute)
powershell -ExecutionPolicy Bypass -File scripts\package.ps1
```

The result is `dist\TechMarket-1.1.0.exe`, about 35 MB. It contains the application, its libraries and a Java runtime reduced to the modules that TechMarket uses and to the date and number formats of its seven languages. `setup-wix.ps1` only unpacks WiX into `tools\wix314` and checks its checksum; it installs nothing. Git ignores `dist\` and `tools\`.

`package.ps1` stops with a message if a step fails. It does not run the tests, so run `mvn test` before you pass an installer on. Its options:

| Option | Meaning | Default |
|---|---|---|
| `-OutputDir <folder>` | Where the installer is put | `dist` |
| `-JdkHome <folder>` | JDK to use; its Java runtime goes into the installer | `JAVA_HOME`, then the `java` on `PATH` |
| `-WixDir <folder>` | Folder with the WiX programs | `tools\wix314`, then `PATH` |
| `-WorkDir <folder>` | Parent folder for temporary files; Latin letters only | Windows temporary folder |
| `-Icon <file.ico>` | Application icon | Standard `jpackage` icon |
| `-Verbose` | Shows every step of `jpackage` | off |

For a new release, raise `<version>` in `pom.xml` first. Windows then recognises the new installer as an update.

## Authentication and registration

1. At the first start, TechMarket asks for the **administrator account**: a username (3–30 letters, digits, `.`, `_` or `-`), a password of at least 8 characters, and the password again.
2. After that, registration is closed. The application, and a trigger in the database, refuse a second account.
3. Every later start opens the sign-in screen. A wrong username and a wrong password give the same message.
4. After 5 failed attempts in a row, sign-in is locked for 30 seconds.
5. **Logout**, or closing the window, removes the user and the encryption key from memory.

> **There is no password reset.** The encryption key is derived from the password, so without it the encrypted phone numbers and addresses cannot be read. Keep the password in a safe place.

## Application modules

| Module | What it does |
|---|---|
| **Dashboard** | Numbers of products, customers and orders; total revenue; products at or below their minimum stock; revenue of the last 6 months that have sales; the 6 most recent orders |
| **Products** | Add, edit and delete products; search by name; filter by category; stock status *In stock*, *Low stock* or *Out of stock* |
| **Categories** | Add, edit, search and delete categories. A category that still contains products cannot be deleted |
| **Customers** | Add, edit and delete customers; search by name or email. A customer with orders cannot be deleted |
| **Orders** | Create orders with one or more products; search by order number or customer; filter by status; view details; cancel an order. Orders are never edited or deleted |
| **Reports** | Sales figures, charts and rankings for a chosen period; the current inventory value and a low-stock report |
| **Settings** | Language of the interface; backup and restore |

Rules worth knowing:

- Creating an order checks the stock and the prices again and takes the products out of stock, all in one transaction. If one product is not available in the ordered quantity, nothing is saved.
- An order keeps the prices that were valid when it was created.
- Cancelling an order returns its products to stock once and cannot be undone.
- A product that is part of an order cannot be deleted.
- If the stock of a product changes while its edit form is open, the save is refused and the form shows the current stock.

## Reports and statistics

The periods are *Today*, *Last 7 days*, *Last 30 days* (the default), *This month* and *All time*. Except for *All time*, each period ends today.

- **Figures:** total, completed and cancelled orders, revenue, units sold and average order value.
- **Charts:** revenue and completed orders per day, or per month for *All time*.
- **Rankings:** top 5 products and best-selling categories (top 5) by units sold, and top 5 customers by money spent.
- **Inventory:** the inventory value (price × quantity of all products), the units in stock, and every product at or below its minimum stock. This part shows the stock as it is now and does not depend on the period.

Only completed orders count as sales. A cancelled order is counted under *Cancelled Orders* and nowhere else. For *Revenue* over all orders and sales by month, choose *All time*. An order does not store a category: its units count for the category that the product has now.

## Languages

The language is chosen on the **Settings** page or at the top right of the sign-in and registration screens: English, Русский, Кыргызча, Қазақша, Türkçe, Deutsch or 中文. The change is immediate.

- The first start uses the language of Windows if it is one of the seven, and English otherwise.
- The choice is saved in `settings.properties` next to the database, so it is kept after a restart and an update. It is not part of a backup.
- All texts, messages, dates and numbers change. Amounts stay in US dollars. Names and descriptions entered by the user are not translated.
- The texts are in `src/main/resources/kg/ecla/techmarket/i18n`, one file for each language. A test checks that all files have the same keys and placeholders.

## Backup and restore

Both are on the **Settings** page.

**Create a backup**

1. Click **Create Backup** and choose a folder and a name. TechMarket suggests `techmarket-backup-<date>_<time>.db`.
2. Wait for the green message with the location and size of the file.
3. Keep a copy outside the computer, for example on a USB drive.

**Restore a backup**

1. Close all other TechMarket windows.
2. Click **Restore Backup** and choose the file. TechMarket checks a copy of it: SQLite format, integrity, version, tables, references and at least one account. A file that fails is refused, and nothing changes.
3. Read the question and click **Restore**, or **Cancel** to change nothing.
4. Sign in again with **the username and password that were valid when the backup was made**.

> **A restore replaces everything:** products, categories, customers, orders and the administrator account. Anything added after the backup is gone from the application.

Before it replaces the data, TechMarket saves the current database in the data folder as `techmarket-before-restore-<date>_<time>.db`. To undo a restore, restore that file.

> **The backup file is not encrypted.** Only customers' phone numbers and addresses stay encrypted in it. Names, emails, orders and the password hash can be read by anyone who has the file. Store it where only you have access.

## Database

### Location and initialization

| | |
|---|---|
| Database file | `%USERPROFILE%\.techmarket\techmarket.db` |
| Other location | `scripts\run.ps1 -Db <file>`, or the Java system property `techmarket.db` |

The folder, the tables and the indexes are created at the first start. Later starts only add what is missing and never change existing records. The database is not stored in the project folder, and `.gitignore` excludes `*.db` files.

### Tables

| Table | Content | References |
|---|---|---|
| `users` | Administrator account: password hash, salts, iterations | – |
| `categories` | Name (unique), description | – |
| `products` | Name, price, quantity, minimum stock | `categories` |
| `customers` | Name, email, encrypted phone and address | – |
| `orders` | Date, total, status | `customers` |
| `order_items` | Quantity and unit price of each product in an order | `orders`, `products` |

Foreign keys are switched on for every connection. Dates are stored as `YYYY-MM-DD`.

## Architecture

TechMarket follows the MVC pattern with separate layers. Each layer only uses the ones below it:

```text
FXML + CSS          screens (view)
controller          reacts to the user, shows results; contains no SQL
service             rules, validation, sign-in, backup and restore
dao                 SQL queries (PreparedStatement only)
db                  connections, schema, transactions, database copy and check
SQLite              techmarket.db
```

```text
TechMarket
├── pom.xml                     Maven build
├── scripts/                    libraries, build, start, Windows installer
├── docs/                       user guide
├── AI_LOG.md                   record of the AI assistance in this project
└── src
    ├── main/java
    │   ├── module-info.java
    │   └── kg/ecla/techmarket
    │       ├── App.java        application entry point
    │       ├── Launcher.java   plain main class that starts App
    │       ├── controller/     screens and dialogs
    │       ├── service/        business rules
    │       ├── dao/            database queries
    │       ├── db/             SQLite connection, schema, transactions
    │       ├── model/          records and enums
    │       ├── security/       password hashing, encryption, session, lock
    │       └── util/           navigation, languages, formatting, dialogs, background work
    ├── main/resources/kg/ecla/techmarket
    │   ├── fxml/               15 screen and dialog layouts
    │   ├── css/                application style; a second file with the Chinese font
    │   └── i18n/               texts of the interface in seven languages
    └── test/java               automated tests
```

## Security

| Topic | Implementation |
|---|---|
| Password | Never stored. The database holds a PBKDF2WithHmacSHA256 hash with 600,000 iterations and a random 16-byte salt |
| Customer phone and address | Encrypted with AES-256-GCM; a new random 12-byte IV for every value and a 128-bit authentication tag |
| Encryption key | Derived from the password with PBKDF2 and a second salt; kept only in memory and overwritten at logout, after a restore and when the window is closed |
| Sign-in | One general error message; 30-second lock after 5 failed attempts |
| SQL | `PreparedStatement` for every statement; user input is never joined into SQL text |
| Restore | The file is checked first; the data is replaced in one transaction; the previous database is kept |

What this does **not** protect: names, emails, products, orders and the username are stored as normal text, both in the database and in backups. Protect the Windows account and the disk, for example with a strong Windows password and disk encryption.

## Testing

```powershell
# All tests
mvn test

# One test class
mvn test "-Dtest=ReportServiceTest"
```

The suite has 540 tests for the security code, the database layer, the business rules, backup and restore, the seven languages, and the real screens (loaded without a window). Every test uses a temporary database; the normal database is never opened. A full run takes a few minutes.

## User guide

- **PDF:** [docs/TechMarket_User_Guide.pdf](docs/TechMarket_User_Guide.pdf), 10 pages.
- **Source:** [docs/guide-src/](docs/guide-src/) with the HTML file, the pictures and the build script.

To rebuild the PDF after a change, you need Windows and Google Chrome; Java and Maven are not needed. Run in PowerShell in the project folder:

```powershell
powershell -ExecutionPolicy Bypass -File docs\guide-src\build-guide.ps1
```

How to change the guide is described in [docs/guide-src/README.md](docs/guide-src/README.md).

## Known limitations

**Not implemented**

- A digital signature for the installer, and an icon of its own; the project has no icon file, so Windows shows the standard `jpackage` icon.
- A choice of the installation folder. It was left out on purpose, because uninstalling deletes the whole folder.
- Changing or resetting the password, and more than one account.
- A free choice of report dates; export or printing of reports.
- Editing or deleting orders; orders can only be cancelled.
- Automatic backups, and encryption of the whole database or backup file.

**Good to know**

- On the Reports page, the low-stock table shows up to ten rows at once; with more products, scroll inside the table. If a long name is cut off in a narrow window, hold the mouse over it to see the whole name.
- The status filter on the Orders page offers *Pending*, but TechMarket itself never creates such orders. New orders are *Completed* at once.
- Prices are in US dollars in every language.
- The translations were made with an AI assistant and have not been checked by native speakers.
- The window for choosing a backup file belongs to Windows and uses its language.
- In the narrow tables of the Reports page, amounts from tens of millions of dollars can be cut off.
- If two TechMarket windows edit the same product name or price, the later save wins. Only the stock is protected.
- The sign-in lock is kept in memory, so it ends when the application is restarted.
- Restoring needs a signed-in administrator. TechMarket does not delete its `techmarket-before-restore-….db` files.
- Only Windows 11 was tested. `setup-libs.ps1` downloads the Windows version of JavaFX, and the installer is for 64-bit Windows with an Intel or AMD processor.
- At the first start JavaFX unpacks its native libraries to `%USERPROFILE%\.openjfx`. Uninstalling does not remove that folder; it can be deleted.

## Troubleshooting

| Problem | Solution |
|---|---|
| `mvn` or `javac` is not recognized | Install Maven or JDK 25 and add its `bin` folder to `PATH`, then open a new PowerShell window |
| `release version 25 not supported` | An older JDK is used. Check `java -version`, `javac -version`, `mvn -version` and `JAVA_HOME` |
| `mvn javafx:run` ends with `InvalidPathException: Illegal char` | The path of the project contains characters such as Cyrillic letters. Move the project, or start it with `scripts\run.ps1`, which works there |
| `lib\ is empty - run scripts\setup-libs.ps1 first` | Run `scripts\setup-libs.ps1` once |
| `WiX was not found` | Run `scripts\setup-wix.ps1` once |
| `The temporary folder has non-Latin characters` | Start `package.ps1` with `-WorkDir` and a folder such as `C:\Temp` |
| PowerShell refuses to run a script | Use the complete command with `-ExecutionPolicy Bypass` as shown above |
| The application starts without the latest code changes | Run `scripts\build.ps1`, then `scripts\run.ps1` |
| "Too many failed attempts" | Wait 30 seconds; the screen counts down |
| "The database is in use" during a restore | Close other TechMarket windows and database tools, then try again |
| "This file cannot be restored" | The message gives the reason. The file is not a TechMarket backup, is damaged, or comes from another version. The current data was not changed |
| The interface is in a language you do not want | Choose another one in the list with the globe: at the top right of the sign-in screen, or on the Settings page |
| The password is forgotten | It cannot be recovered. To start again with an empty store, close TechMarket and **rename** (do not delete) `techmarket.db` in the data folder; the next start asks for a new account. If you find the old password later, sign in to the new store and restore the renamed file |

## Author and repository

- **Author:** [alan4512](https://github.com/alan4512)
- **Repository:** <https://github.com/alan4512/TechMarket>
- **AI assistance:** the project was developed with Claude Code. [AI_LOG.md](AI_LOG.md) documents the prompts, decisions, errors and checks.
