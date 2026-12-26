package kg.ecla.techmarket.service;

import static kg.ecla.techmarket.db.DatabaseContent.execute;
import static kg.ecla.techmarket.db.DatabaseContent.query;
import static kg.ecla.techmarket.db.DatabaseContent.rows;
import static kg.ecla.techmarket.db.DatabaseContent.schema;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.dao.SalesData;
import kg.ecla.techmarket.dao.UserDao;
import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.DatabaseContent;
import kg.ecla.techmarket.db.OldDatabases;
import kg.ecla.techmarket.model.BackupResult;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.security.LoginLockout;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.util.Messages;

/**
 * Backup and restore with real files. Every database is created in a temporary folder: {@code data/} stands for the
 * app's data folder, {@code backups/} for the folder the user chooses. The time is fixed.
 */
class BackupServiceTest {

    private static final String PHONE = "+996 555 123 456";
    private static final String ADDRESS = "Бишкек, ул. Киевская 1";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-26T15:40:12Z"), ZoneOffset.UTC);
    private static final String KEPT = "techmarket-before-restore-2026-12-26_15-40-12.db";

    @TempDir Path tempDir;
    private Path data;
    private Path backups;
    private Store store;

    /** One installation of the app: a database file with one account, and the services that work on it. */
    private final class Store {
        final Path file;
        final Database database;
        final AuthService auth;
        final CustomerService customers;
        final BackupService backup;

        Store(Path file, String username, String password) throws SQLException {
            this.file = file;
            database = new Database(file);
            database.initSchema();
            OldDatabases.addAccountFromBeforeTheOneAccountRule(database, username, password); // fewer hash rounds: fast
            auth = new AuthService(new UserDao(database), new LoginLockout());
            customers = new CustomerService(new CustomerDao(database, Session::encryptionKey));
            backup = service(Duration.ofSeconds(10));
        }

        BackupService service(Duration patience) {
            return new BackupService(database, auth, CLOCK, patience);
        }

        void signIn(String username, String password) throws AuthException {
            auth.login(username, password.toCharArray());
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        data = Files.createDirectory(tempDir.resolve("data"));
        backups = Files.createDirectory(tempDir.resolve("Резервные копии")); // not only ASCII in the path
        store = new Store(data.resolve("techmarket.db"), "admin", "password1");
        store.signIn("admin", "password1");
        Customer aigul = store.customers.save(null, new CustomerInput("Айгуль Бекова", PHONE, "aigul@example.com", ADDRESS));
        SalesData sales = new SalesData(store.database);
        SalesData.Item laptop = sales.product("Laptop", "1199.99");
        sales.order("2026-12-01", aigul.id(), laptop.times(1), sales.product("Mouse", "25.50").times(2));
        sales.cancelledOrder("2026-12-02", aigul.id(), laptop.times(3));
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private Path newBackup() throws ValidationException {
        return store.backup.createBackup(backups.resolve("backup.db"), false).file();
    }

    /** Something that happens after the backup, so that a restore has a visible effect. */
    private void changeStore() throws Exception {
        store.customers.save(null, new CustomerInput("Bakyt, after the backup", "+996 700 111 222", null, null));
        execute(store.file, "UPDATE products SET price = 1, quantity = 2");
        execute(store.file, "DELETE FROM order_items");
        execute(store.file, "DELETE FROM orders");
    }

    /** Another program that switched the database to WAL mode. While it is open, new records stay in the -wal file. */
    private Connection openInWalMode() throws SQLException {
        Connection c = DatabaseContent.open(store.file);
        assertEquals(List.of("wal"), query(c, "PRAGMA journal_mode = WAL"));
        query(c, "SELECT count(*) FROM orders"); // SQLite opens the -wal file only at the next read
        return c;
    }

    private void restore(Path file) throws ValidationException {
        store.backup.restore(store.backup.openBackup(file));
    }

    private static List<String> names(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(f -> f.getFileName().toString()).sorted().toList();
        }
    }

    /** The current database is byte for byte the same, nothing was left behind, and the user is still signed in. */
    private void assertNothingChanged(byte[] before) throws IOException {
        assertArrayEquals(before, Files.readAllBytes(store.file));
        assertEquals(List.of("techmarket.db"), names(data));
        assertTrue(Session.isActive());
        assertEquals(PHONE, store.customers.search("айгуль").get(0).phone(), "the key still works");
    }

    private void assertRefused(Path file, String reason) throws IOException {
        byte[] before = Files.readAllBytes(store.file);
        ValidationException e = assertThrows(ValidationException.class, () -> store.backup.openBackup(file));
        assertEquals("This file cannot be restored. " + reason + " Nothing was changed.", e.getMessage());
        assertNothingChanged(before);
    }

    // ---------- backup ----------

    @Test
    void aBackupIsSavedAsOneFileUnderTheChosenName() throws Exception {
        byte[] before = Files.readAllBytes(store.file);
        assertEquals(Optional.empty(), store.backup.lastBackup());

        BackupResult result = store.backup.createBackup(backups.resolve("monday.db"), false);

        assertEquals(backups.resolve("monday.db"), result.file());
        assertEquals(Files.size(result.file()), result.size());
        assertEquals(LocalDateTime.parse("2026-12-26T15:40:12"), result.createdAt());
        assertEquals(Optional.of(result), store.backup.lastBackup());
        assertEquals(List.of("monday.db"), names(backups));
        assertNothingChanged(before);
    }

    @Test
    void theSuggestedNameHoldsTheDateAndTime() {
        assertEquals("techmarket-backup-2026-12-26_15-40-12.db", store.backup.suggestedFileName());
    }

    @Test
    void aNameWithoutTheExtensionGetsIt() throws Exception {
        assertEquals(backups.resolve("monday.db"),
                store.backup.createBackup(backups.resolve("monday"), false).file());
        assertEquals(backups.resolve("store v1.2.db"), BackupService.withExtension(backups.resolve("store v1.2")));
        assertEquals(backups.resolve("STORE.DB"), BackupService.withExtension(backups.resolve("STORE.DB")));
    }

    @Test
    void aBackupHasEveryTableIndexAndTrigger() throws Exception {
        Path backup = newBackup();

        assertEquals(List.of("categories", "customers", "order_items", "orders", "products", "users"),
                query(backup, "SELECT name FROM sqlite_schema WHERE type = 'table' AND name <> 'sqlite_sequence' ORDER BY name"));
        assertEquals(schema(store.file), schema(backup));
        assertEquals(List.of("ok"), query(backup, "PRAGMA integrity_check"));
    }

    @Test
    void aBackupHasEveryRecord() throws Exception {
        List<String> current = rows(store.file);
        assertEquals(1 + 1 + 2 + 1 + 2 + 3 + 6, current.size(), "account, category, products, customer, orders, lines, last ids");

        assertEquals(current, rows(newBackup()));
    }

    @Test
    void phonesAddressesAndTheKeyAreNotReadableInABackup() throws Exception {
        String key = HexFormat.of().formatHex(Session.encryptionKey());
        String backup = HexFormat.of().formatHex(Files.readAllBytes(newBackup()));

        assertTrue(backup.contains(hex("Айгуль Бекова")), "control: names are not encrypted");
        assertFalse(backup.contains(hex(PHONE)));
        assertFalse(backup.contains(hex(ADDRESS)));
        assertFalse(backup.contains(hex("password1")));
        assertFalse(backup.contains(key));
    }

    private static String hex(String text) {
        return HexFormat.of().formatHex(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void aBackupOfADatabaseInWalModeHasTheRecordsThatAreNotInTheDbFileYet() throws Exception {
        try (Connection open = openInWalMode()) {
            store.customers.save(null, new CustomerInput("In the wal file", "+996 700 111 222", null, null));

            Path plainCopy = Files.copy(store.file, tempDir.resolve("plain-copy.db"));
            assertEquals(List.of("1"), query(plainCopy, "SELECT count(*) FROM customers"), "control: a plain copy loses it");

            Path backup = newBackup();
            assertEquals(List.of("backup.db"), names(backups), "one file is enough");
            assertEquals(List.of("delete"), query(backup, "PRAGMA journal_mode"));
            assertEquals(rows(store.file), rows(backup));
            assertEquals(List.of("2"), query(backup, "SELECT count(*) FROM customers"));
        }
    }

    @Test
    void anExistingFileIsReplacedOnlyWithPermission() throws Exception {
        Path target = backups.resolve("backup.db");
        Files.writeString(target, "an older file");

        ValidationException e = assertThrows(ValidationException.class, () -> store.backup.createBackup(target, false));
        assertEquals("A file with this name already exists. It was not changed.", e.getMessage());
        assertEquals("an older file", Files.readString(target));
        assertThrows(ValidationException.class, () -> store.backup.createBackup(backups.resolve("backup"), false),
                "also if the name only gets its .db here");

        store.backup.createBackup(target, true);
        assertEquals(rows(store.file), rows(target));
        assertEquals(List.of("backup.db"), names(backups));
    }

    @Test
    void aFolderThatDoesNotExistIsAnErrorThatTheUserCanUnderstand() throws Exception {
        byte[] before = Files.readAllBytes(store.file);
        Path missing = backups.resolve("no such folder").resolve("backup.db");

        DataAccessException e = assertThrows(DataAccessException.class, () -> store.backup.createBackup(missing, false));

        assertEquals("The backup could not be saved. Check that the folder still exists, that you may write to it and "
                + "that there is enough free space.", e.getMessage());
        assertEquals(List.of(), names(backups));
        assertEquals(Optional.empty(), store.backup.lastBackup());
        assertNothingChanged(before);
    }

    @Test
    void ifTheFileCannotBeReplacedNoPartOfABackupIsLeftBehind() throws Exception {
        byte[] before = Files.readAllBytes(store.file);
        Path folder = Files.createDirectories(backups.resolve("backup.db").resolve("not empty")).getParent();

        assertThrows(DataAccessException.class, () -> store.backup.createBackup(folder, true));

        assertEquals(List.of("backup.db"), names(backups));
        assertEquals(List.of("not empty"), names(folder));
        assertNothingChanged(before);
    }

    @Test
    void theCurrentDatabaseIsNeverABackupTarget() throws Exception {
        byte[] before = Files.readAllBytes(store.file);
        Path otherSpelling = backups.resolve("..").resolve("data").resolve("techmarket.db");

        for (Path target : List.of(store.file, otherSpelling, data.resolve("techmarket"))) {
            ValidationException e = assertThrows(ValidationException.class, () -> store.backup.createBackup(target, true));
            assertEquals("TechMarket is working with this file. Choose another name or folder for the backup.", e.getMessage());
        }
        assertNothingChanged(before);
    }

    @Test
    void aDamagedDatabaseDoesNotReplaceAnOlderGoodBackup() throws Exception {
        Path good = newBackup();
        List<String> goodRows = rows(good);
        DatabaseContent.emptyIndex(store.file, "idx_orders_customer");

        ValidationException e = assertThrows(ValidationException.class, () -> store.backup.createBackup(good, true));

        assertEquals("The backup was not saved, because the copy of the current database did not pass the check. "
                + "The file is damaged or incomplete.", e.getMessage());
        assertEquals(goodRows, rows(good));
        assertEquals(List.of("backup.db"), names(backups));
        assertEquals(List.of("techmarket.db"), names(data));
    }

    @Test
    void aDatabaseThatCannotBeReadIsAnErrorThatTheUserCanUnderstand() throws Exception {
        Path good = newBackup();
        List<String> goodRows = rows(good);
        Files.writeString(store.file, "overwritten by another program ".repeat(300));

        DataAccessException e = assertThrows(DataAccessException.class, () -> store.backup.createBackup(good, true));

        assertEquals("The backup was not created, because the database could not be read. Try again in a moment.",
                e.getMessage());
        assertEquals(goodRows, rows(good));
        assertEquals(List.of("techmarket.db"), names(data));
    }

    // ---------- checking a chosen file ----------

    @Test
    void openingABackupTellsWhatIsInItAndChangesNothing() throws Exception {
        Path backup = newBackup();
        byte[] backupBytes = Files.readAllBytes(backup);
        changeStore();
        byte[] before = Files.readAllBytes(store.file);

        try (StagedBackup staged = store.backup.openBackup(backup)) {
            assertEquals("backup.db", staged.name());
            assertEquals(List.of("admin"), staged.accounts());
            assertEquals(2, staged.products());
            assertEquals(1, staged.customers());
            assertEquals(2, staged.orders());
            assertEquals(2, names(data).size(), "the checked copy lies next to the database");
        }

        // Closing it is what happens when the user cancels.
        assertNothingChanged(before);
        assertArrayEquals(backupBytes, Files.readAllBytes(backup));
        assertEquals(List.of("backup.db"), names(backups));
    }

    @Test
    void aFileThatIsNotADatabaseIsRefused() throws Exception {
        Path text = Files.writeString(backups.resolve("notes.db"), "Not a database. ".repeat(500));
        assertRefused(text, "The file is not a TechMarket backup.");
        assertRefused(Files.createFile(backups.resolve("empty.db")), "The file is not a TechMarket backup.");
    }

    @Test
    void aBackupThatFailsTheIntegrityCheckIsRefused() throws Exception {
        Path backup = newBackup();
        DatabaseContent.emptyIndex(backup, "idx_orders_customer");
        assertNotEquals(List.of("ok"), query(backup, "PRAGMA integrity_check"), "control");
        assertRefused(backup, "The file is damaged or incomplete.");
    }

    @Test
    void aBackupWithoutARequiredTableIsRefused() throws Exception {
        Path backup = newBackup();
        execute(backup, "DROP TABLE order_items");
        assertRefused(backup, "The file is not a complete TechMarket backup: some of its tables are missing.");
    }

    @Test
    void aBackupOfANewerSchemaVersionIsRefused() throws Exception {
        Path backup = newBackup();
        execute(backup, "PRAGMA user_version = 1");
        assertRefused(backup, "The file comes from a version of TechMarket that does not work with this one.");
    }

    @Test
    void aFileThatDoesNotExistIsAnError() throws Exception {
        byte[] before = Files.readAllBytes(store.file);
        DataAccessException e = assertThrows(DataAccessException.class,
                () -> store.backup.openBackup(backups.resolve("removed.db")));
        assertTrue(e.getMessage().startsWith("The file could not be read or copied."), e.getMessage());
        assertNothingChanged(before);
    }

    @Test
    void theCurrentDatabaseCannotBeChosenAsABackup() throws Exception {
        byte[] before = Files.readAllBytes(store.file);
        ValidationException e = assertThrows(ValidationException.class, () -> store.backup.openBackup(store.file));
        assertEquals("TechMarket is working with this file already. Choose a backup.", e.getMessage());
        assertNothingChanged(before);
    }

    // ---------- restore ----------

    @Test
    void aRestoreBringsBackEveryRecordOfTheBackup() throws Exception {
        List<String> saved = rows(store.file);
        Path backup = newBackup();
        changeStore();
        assertNotEquals(saved, rows(store.file), "control");

        restore(backup);

        assertEquals(saved, rows(store.file));
        assertEquals(schema(backup), schema(store.file));
        assertEquals(List.of("ok"), query(store.file, "PRAGMA integrity_check"));
        assertEquals(List.of(KEPT, "techmarket.db"), names(data), "no temporary file is left");
    }

    @Test
    void aRestoreEndsTheSessionAndClearsTheKeyFromMemory() throws Exception {
        Path backup = newBackup();
        byte[] key = Session.encryptionKey(); // the very array that the session holds, not a copy
        assertFalse(Arrays.equals(new byte[key.length], key), "control");

        restore(backup);

        assertArrayEquals(new byte[key.length], key);
        assertFalse(Session.isActive());
        assertThrows(IllegalStateException.class, Session::encryptionKey);
        assertThrows(DataAccessException.class, () -> store.customers.search(""), "no customer data without signing in");

        store.signIn("admin", "password1");
        assertEquals(PHONE, store.customers.search("").get(0).phone());
        assertEquals(ADDRESS, store.customers.search("").get(0).address());
    }

    @Test
    void aBackupCanBeRestoredInAnotherInstallationWithItsOwnAccount() throws Exception {
        Path backup = newBackup();
        store.auth.logout();
        Path otherData = Files.createDirectory(tempDir.resolve("other computer"));
        Store other = new Store(otherData.resolve("techmarket.db"), "newadmin", "password2");
        other.signIn("newadmin", "password2");

        other.backup.restore(other.backup.openBackup(backup));

        assertFalse(Session.isActive());
        assertThrows(AuthException.class, () -> other.signIn("newadmin", "password2"), "that account was replaced");
        other.signIn("admin", "password1");
        assertEquals(PHONE, other.customers.search("").get(0).phone(), "read with the key of the backup's account");
    }

    @Test
    void thePreviousDatabaseIsKeptAndCanBeRestoredToo() throws Exception {
        Path backup = newBackup();
        changeStore();
        List<String> previous = rows(store.file);

        Path kept = store.backup.restore(store.backup.openBackup(backup));
        assertEquals(data.resolve(KEPT), kept);
        assertEquals(previous, rows(kept));

        // A real clock would give the second copy another name; with the fixed one the first has to move away.
        Path moved = Files.move(kept, backups.resolve("undo.db"));
        restore(moved);
        assertEquals(previous, rows(store.file));
    }

    @Test
    void ifThePreviousDatabaseCannotBeKeptNothingIsRestored() throws Exception {
        Path backup = newBackup();
        changeStore();
        byte[] before = Files.readAllBytes(store.file);
        Files.writeString(data.resolve(KEPT), "this name is taken");

        DataAccessException e = assertThrows(DataAccessException.class, () -> restore(backup));

        assertTrue(e.getMessage().startsWith("The backup could not be restored. The current data was not changed."), e.getMessage());
        assertEquals("this name is taken", Files.readString(data.resolve(KEPT)));
        Files.delete(data.resolve(KEPT));
        assertNothingChanged(before);
    }

    @Test
    void whileAnotherProgramUsesTheDatabaseNothingIsRestored() throws Exception {
        Path backup = newBackup();
        changeStore();
        byte[] before = Files.readAllBytes(store.file);
        try (Connection otherWindow = DatabaseContent.open(store.file)) {
            execute(otherWindow, "BEGIN IMMEDIATE");

            DataAccessException e = assertThrows(DataAccessException.class, () -> restore(backup));
            assertEquals("The database is in use. Close other TechMarket windows and other programs that use it, "
                    + "then try again. Nothing was changed.", e.getMessage());
        }
        assertNothingChanged(before);

        restore(backup);
        assertEquals(rows(backup), rows(store.file), "afterwards the same backup can be restored");
    }

    @Test
    void aDatabaseFileThatCannotBeWrittenIsNotReplaced() throws Exception {
        Path backup = newBackup();
        changeStore();
        byte[] before = Files.readAllBytes(store.file);
        assertTrue(store.file.toFile().setReadOnly());
        try {
            DataAccessException e = assertThrows(DataAccessException.class, () -> restore(backup));
            assertTrue(e.getMessage().startsWith("The backup could not be restored. The current data was not changed."), e.getMessage());
        } finally {
            assertTrue(store.file.toFile().setWritable(true));
        }
        assertArrayEquals(before, Files.readAllBytes(store.file));
        assertTrue(Session.isActive());
        assertEquals(List.of(KEPT, "techmarket.db"), names(data), "after an unusual error the extra copy is kept");
        assertEquals(rows(store.file), rows(data.resolve(KEPT)));
    }

    @Test
    void aReportThatIsStillReadingFinishesFirstAndWithTheOldData() throws Exception {
        Path backup = newBackup();
        changeStore();
        CountDownLatch opened = new CountDownLatch(1);
        AtomicReference<List<String>> customers = new AtomicReference<>();
        Thread report = new Thread(() -> {
            try (Connection c = store.database.getConnection()) {
                opened.countDown();
                Thread.sleep(500); // it holds no SQLite lock, so only the app itself knows about this connection
                customers.set(query(c, "SELECT count(*) FROM customers"));
            } catch (SQLException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        });
        report.start();
        assertTrue(opened.await(10, TimeUnit.SECONDS));

        restore(backup);

        assertEquals(List.of("2"), customers.get(), "the restore waited, so the report did not see the restored data");
        assertEquals(rows(backup), rows(store.file));
    }

    @Test
    void ifAConnectionOfTheAppStaysOpenNothingIsRestored() throws Exception {
        Path backup = newBackup();
        changeStore();
        byte[] before = Files.readAllBytes(store.file);
        BackupService impatient = store.service(Duration.ofMillis(100));
        try (Connection open = store.database.getConnection()) {
            DataAccessException e = assertThrows(DataAccessException.class,
                    () -> impatient.restore(impatient.openBackup(backup)));
            assertTrue(e.getMessage().startsWith("The database is in use."), e.getMessage());
            assertEquals(List.of("2"), query(open, "SELECT count(*) FROM customers"), "the connection still works");
        }
        assertNothingChanged(before);
    }

    @Test
    void aDatabaseInWalModeIsReplacedCompletely() throws Exception {
        Path backup = newBackup();
        try (Connection open = openInWalMode()) {
            changeStore();
            assertTrue(Files.size(Path.of(store.file + "-wal")) > 0, "control: the changes are in the -wal file");

            restore(backup);
        }
        assertEquals(rows(backup), rows(store.file));
        assertEquals(List.of("ok"), query(store.file, "PRAGMA integrity_check"));
        assertEquals(List.of(KEPT, "techmarket.db"), names(data), "no -wal or -shm file is left");
        assertEquals(List.of("2"), query(data.resolve(KEPT), "SELECT count(*) FROM customers"),
                "the kept database has the changes from the -wal file");
    }

    @Test
    void aCopyOfADatabaseTogetherWithItsWalFileIsRestoredCompletely() throws Exception {
        Path copied = backups.resolve("copied by hand.db");
        try (Connection open = openInWalMode()) {
            store.customers.save(null, new CustomerInput("In the wal file", "+996 700 111 222", null, null));
            Files.copy(store.file, copied);
            Files.copy(Path.of(store.file + "-wal"), Path.of(copied + "-wal"));
        }
        List<String> saved = rows(store.file);
        changeStore();
        query(store.file, "PRAGMA journal_mode = DELETE"); // the mode in which TechMarket creates its database

        restore(copied);

        assertEquals(saved, rows(store.file));
        assertEquals(List.of("delete"), query(store.file, "PRAGMA journal_mode"), "WAL mode is not taken over");
        assertEquals(List.of("copied by hand.db", "copied by hand.db-wal"), names(backups), "the chosen files are untouched");
    }

    @Test
    void aWriteProtectedBackupCanBeRestoredAndStaysAsItIs() throws Exception {
        Path backup = newBackup();
        List<String> saved = rows(backup);
        Files.setLastModifiedTime(backup, FileTime.from(Instant.parse("2026-12-20T08:00:00Z")));
        assertTrue(backup.toFile().setReadOnly());
        try {
            changeStore();
            restore(backup);
        } finally {
            assertTrue(backup.toFile().setWritable(true));
        }
        assertEquals(saved, rows(store.file));
        assertEquals(Instant.parse("2026-12-20T08:00:00Z"), Files.getLastModifiedTime(backup).toInstant());
        assertEquals(List.of(KEPT, "techmarket.db"), names(data));
        execute(store.file, "UPDATE products SET quantity = 1"); // the restored database can be written
    }

    @Test
    void whatWasCheckedIsRestoredEvenIfTheChosenFileChangesMeanwhile() throws Exception {
        List<String> saved = rows(store.file);
        Path backup = newBackup();
        changeStore();

        StagedBackup staged = store.backup.openBackup(backup);
        Files.writeString(backup, "changed while the user was reading the question");
        store.backup.restore(staged);

        assertEquals(saved, rows(store.file));
    }

    @Test
    void ifTheCheckedCopyIsGoneTheDatabaseIsNotEmptied() throws Exception {
        Path backup = newBackup();
        changeStore();
        byte[] before = Files.readAllBytes(store.file);

        StagedBackup cleanedUp = store.backup.openBackup(backup);
        Files.delete(cleanedUp.file()); // for example by a program that removes *.tmp files
        ValidationException e = assertThrows(ValidationException.class, () -> store.backup.restore(cleanedUp));
        assertEquals("The checked copy of the backup is no longer there. Choose the backup again. Nothing was changed.",
                e.getMessage());

        StagedBackup emptied = store.backup.openBackup(backup);
        Files.write(emptied.file(), new byte[0]);
        assertThrows(ValidationException.class, () -> store.backup.restore(emptied));

        assertNothingChanged(before);
    }

    @Test
    void aBackupFromAnOlderVersionGetsTheOneAccountRule() throws Exception {
        Path backup = newBackup();
        execute(backup, "DROP TRIGGER users_single_admin");
        execute(backup, "DROP INDEX idx_orders_date");

        restore(backup);

        assertEquals(List.of("idx_orders_date", "users_single_admin"), query(store.file,
                "SELECT name FROM sqlite_schema WHERE name IN ('idx_orders_date', 'users_single_admin') ORDER BY name"));
        SQLException e = assertThrows(SQLException.class, () -> execute(store.file, "INSERT INTO users "
                + "(username, password_hash, password_salt, iterations, key_salt, created_at) VALUES ('x', 'x', 'x', 1, 'x', 'x')"));
        assertTrue(e.getMessage().contains(Messages.get(AuthService.REGISTRATION_CLOSED)), e.getMessage());
    }

    @Test
    void severalAccountsOfAnEarlyVersionAreKept() throws Exception {
        OldDatabases.addAccountFromBeforeTheOneAccountRule(store.database, "clerk", "password2");
        Path backup = newBackup();
        execute(store.file, "DELETE FROM users WHERE username = 'clerk'");

        try (StagedBackup staged = store.backup.openBackup(backup)) {
            assertEquals(List.of("admin", "clerk"), staged.accounts());
        }
        restore(backup);
        assertEquals(2, store.auth.accountCount());
    }
}
