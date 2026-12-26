package kg.ecla.techmarket.db;

import static kg.ecla.techmarket.db.DatabaseContent.execute;
import static kg.ecla.techmarket.db.DatabaseContent.query;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.SalesData;
import kg.ecla.techmarket.db.InvalidDatabaseException.Reason;

/** Which files count as a TechMarket database. Every test starts with a valid one and changes a single thing. */
class DatabaseValidatorTest {

    @TempDir Path tempDir;
    private Path file;

    @BeforeEach
    void setUp() throws Exception {
        file = tempDir.resolve("store.db");
        Database database = new Database(file);
        database.initSchema();
        OldDatabases.addAccountFromBeforeTheOneAccountRule(database, "admin", "password1");
        SalesData sales = new SalesData(database);
        long customer = sales.customer("Айгуль Бекова");
        sales.order("2026-12-01", customer, sales.product("Laptop", "1199.99").times(1),
                sales.product("Mouse", "25.50").times(2));
    }

    private void assertValid() {
        assertDoesNotThrow(() -> DatabaseValidator.validate(file));
    }

    private InvalidDatabaseException assertRefused(Reason expected) {
        InvalidDatabaseException e = assertThrows(InvalidDatabaseException.class, () -> DatabaseValidator.validate(file));
        assertEquals(expected, e.reason(), e.getMessage());
        return e;
    }

    /** Replaces one piece of a table's definition, as another program or another version could. */
    private void redefine(String table, String from, String to) throws SQLException {
        String old = query(file, "SELECT sql FROM sqlite_schema WHERE name = ?", table).get(0);
        assertTrue(old.contains(from), old);
        try (var c = DatabaseContent.open(file)) {
            execute(c, "PRAGMA writable_schema = ON");
            execute(c, "UPDATE sqlite_schema SET sql = ? WHERE name = ?", old.replace(from, to), table);
        }
    }

    @Test
    void aDatabaseOfThisVersionIsValidAndIsNotChangedByTheCheck() throws Exception {
        byte[] before = Files.readAllBytes(file);

        assertValid();

        assertTrue(Arrays.equals(before, Files.readAllBytes(file)));
        assertEquals(List.of(file), filesInFolder());
    }

    private List<Path> filesInFolder() throws IOException {
        try (var files = Files.list(tempDir)) {
            return files.toList();
        }
    }

    @Test
    void aDatabaseFromAnOlderVersionIsValid() throws Exception {
        execute(file, "DROP TRIGGER users_single_admin"); // versions before Stage 6 had no trigger
        execute(file, "DROP INDEX idx_orders_date");
        OldDatabases.addAccountFromBeforeTheOneAccountRule(new Database(file), "clerk", "password2");
        execute(file, "DROP TRIGGER users_single_admin");

        assertValid();
    }

    @Test
    void extraTablesOfAnotherProgramAreHarmless() throws Exception {
        execute(file, "CREATE TABLE notes (text TEXT)");
        execute(file, "CREATE INDEX idx_extra ON products(name)");

        assertValid();
    }

    @Test
    void aFileThatIsNotADatabaseIsRefused() throws Exception {
        Files.writeString(file, "This is a text file that was renamed to .db. ".repeat(200));
        assertRefused(Reason.NOT_A_DATABASE);
    }

    @Test
    void anEmptyFileIsRefusedAlthoughSqliteWouldOpenIt() throws Exception {
        Files.write(file, new byte[0]);
        assertEquals(List.of("ok"), query(file, "PRAGMA integrity_check"), "control: an empty database for SQLite");
        assertRefused(Reason.NOT_A_DATABASE);
    }

    @Test
    void aMissingFileIsAnErrorAndIsNotCreated() throws Exception {
        Files.delete(file);
        assertThrows(IOException.class, () -> DatabaseValidator.validate(file));
        assertEquals(List.of(), filesInFolder());
    }

    @Test
    void aDamagedTableIsFound() throws Exception {
        DatabaseContent.damageTable(file, "orders");
        assertRefused(Reason.DAMAGED);
    }

    @Test
    void anIndexThatDoesNotMatchItsTableIsFound() throws Exception {
        DatabaseContent.emptyIndex(file, "idx_orders_customer");
        assertEquals(List.of("1250.99"), query(file, "SELECT total FROM orders"), "control: the table is still readable");
        assertEquals(List.of("0"), query(file, "SELECT count(*) FROM orders"), "control: but SQLite counts in the index");

        InvalidDatabaseException e = assertRefused(Reason.DAMAGED);
        assertTrue(e.getMessage().contains("idx_orders_customer"), "found by integrity_check: " + e.getMessage());
    }

    @Test
    void aFileThatWasCopiedOnlyInPartIsRefused() throws Exception {
        byte[] all = Files.readAllBytes(file);
        Files.write(file, Arrays.copyOf(all, all.length / 2));
        assertRefused(Reason.DAMAGED);

        Files.write(file, Arrays.copyOf(all, 16)); // only the header
        assertRefused(Reason.DAMAGED);
    }

    @Test
    void aNewerOrUnknownVersionIsRefused() throws Exception {
        execute(file, "PRAGMA user_version = 1");
        assertRefused(Reason.OTHER_VERSION);

        execute(file, "PRAGMA user_version = -1");
        assertRefused(Reason.OTHER_VERSION);

        execute(file, "PRAGMA user_version = 0");
        assertValid();
    }

    @Test
    void theDatabaseOfAnotherProgramIsRefused() throws Exception {
        Files.delete(file);
        execute(file, "CREATE TABLE users (id INTEGER PRIMARY KEY, name TEXT)");
        execute(file, "INSERT INTO users VALUES (1, 'admin')");

        InvalidDatabaseException e = assertRefused(Reason.MISSING_TABLES);
        assertTrue(e.getMessage().contains("[categories, customers, order_items, orders, products]"), e.getMessage());
    }

    @Test
    void everyTableIsRequired() throws Exception {
        execute(file, "DROP TABLE order_items");
        InvalidDatabaseException e = assertRefused(Reason.MISSING_TABLES);
        assertTrue(e.getMessage().contains("[order_items]"), e.getMessage());

        execute(file, "CREATE VIEW order_items AS SELECT 1 AS id");
        assertRefused(Reason.MISSING_TABLES); // a view with the name is not the table
    }

    @Test
    void aMissingOrAdditionalColumnIsRefused() throws Exception {
        execute(file, "ALTER TABLE customers DROP COLUMN address_enc");
        assertTrue(assertRefused(Reason.DIFFERENT_TABLES).getMessage().contains("customers"));

        execute(file, "ALTER TABLE customers ADD COLUMN address_enc TEXT");
        assertValid(); // the order of the columns does not matter
        execute(file, "ALTER TABLE customers ADD COLUMN birthday TEXT");
        assertRefused(Reason.DIFFERENT_TABLES);
    }

    @Test
    void aColumnOfAnotherTypeOrWithoutItsNotNullRuleIsRefused() throws Exception {
        redefine("products", "created_at          TEXT NOT NULL", "created_at          DATE NOT NULL");
        assertRefused(Reason.DIFFERENT_TABLES);
        redefine("products", "created_at          DATE NOT NULL", "created_at          TEXT");
        assertRefused(Reason.DIFFERENT_TABLES);
        redefine("products", "created_at          TEXT", "created_at          TEXT NOT NULL");
        assertValid();
    }

    @Test
    void aMissingForeignKeyIsRefused() throws Exception {
        redefine("orders", "REFERENCES customers(id) ON DELETE RESTRICT", "");
        assertRefused(Reason.DIFFERENT_TABLES);
    }

    @Test
    void anotherDeleteRuleIsRefused() throws Exception {
        redefine("orders", "ON DELETE RESTRICT", "ON DELETE CASCADE"); // deleting a customer would delete the orders
        assertRefused(Reason.DIFFERENT_TABLES);
    }

    @Test
    void aUniqueRuleThatTheAppDoesNotHaveIsRefused() throws Exception {
        execute(file, "CREATE UNIQUE INDEX one_customer_per_name ON customers(name)");
        assertRefused(Reason.DIFFERENT_TABLES);
    }

    @Test
    void aForeignTriggerIsRefused() throws Exception {
        execute(file, "CREATE TRIGGER surprise AFTER INSERT ON customers BEGIN DELETE FROM orders; END");
        assertRefused(Reason.UNKNOWN_TRIGGER);
    }

    @Test
    void aForeignTriggerIsAlsoRefusedUnderTheNameOfTheAppsOwnTrigger() throws Exception {
        execute(file, "DROP TRIGGER users_single_admin");
        execute(file, "CREATE TRIGGER users_single_admin AFTER INSERT ON customers BEGIN DELETE FROM orders; END");
        assertRefused(Reason.UNKNOWN_TRIGGER);
    }

    @Test
    void recordsThatReferToMissingRecordsAreFound() throws Exception {
        execute(file, "DELETE FROM customers"); // possible in a program that does not switch foreign keys on
        assertEquals(List.of("ok"), query(file, "PRAGMA integrity_check"), "control: SQLite's check does not see it");
        assertRefused(Reason.BROKEN_REFERENCES);
    }

    @Test
    void aDatabaseWithoutAnAccountIsRefused() throws Exception {
        execute(file, "DELETE FROM users");
        assertRefused(Reason.NO_ACCOUNT);
    }

    @Test
    void theTextForTheUserNamesNoTechnicalDetail() {
        for (Reason reason : Reason.values()) {
            String text = reason.text();
            assertTrue(text.endsWith("."), text);
            for (String detail : List.of("SQL", "PRAGMA", "user_version", "order_items", "Exception")) {
                assertTrue(!text.contains(detail), text);
            }
        }
    }
}
