package kg.ecla.techmarket.db;

import static kg.ecla.techmarket.db.DatabaseContent.execute;
import static kg.ecla.techmarket.db.DatabaseContent.open;
import static kg.ecla.techmarket.db.DatabaseContent.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The copy itself, with other connections and SQLite's WAL mode in the way. Two simple tables are enough here. */
class DatabaseCopyTest {

    private static final String READ = "SELECT text FROM notes ORDER BY text";

    @TempDir Path tempDir;
    private Path source;
    private Path target;

    @BeforeEach
    void setUp() throws SQLException {
        source = notes("source.db", "new 1", "new 2");
        target = notes("target.db", "old");
    }

    private Path notes(String name, String... texts) throws SQLException {
        Path file = tempDir.resolve(name);
        execute(file, "CREATE TABLE notes (text TEXT)");
        for (String text : texts) {
            execute(file, "INSERT INTO notes VALUES (?)", text);
        }
        return file;
    }

    private static void copy(Path from, Path to) throws SQLException {
        try (Connection c = open(from)) {
            DatabaseCopy.copy(c, to);
        }
    }

    private static Path wal(Path file) {
        return Path.of(file + "-wal");
    }

    @Test
    void theTargetGetsExactlyTheContentOfTheSource() throws Exception {
        execute(target, "CREATE TABLE only_in_the_target (x)");

        copy(source, target);

        assertEquals(List.of("new 1", "new 2"), query(target, READ));
        assertEquals(DatabaseContent.schema(source), DatabaseContent.schema(target));
        assertEquals(List.of("ok"), query(target, "PRAGMA integrity_check"));
    }

    @Test
    void recordsThatAreOnlyInTheWalFileAreCopiedToo() throws Exception {
        try (Connection writer = open(source)) {
            query(writer, "PRAGMA journal_mode = WAL");
            execute(writer, "INSERT INTO notes VALUES (?)", "only in the -wal file");
            assertTrue(Files.size(wal(source)) > 0);

            Path plainCopy = Files.copy(source, tempDir.resolve("plain-copy.db"));
            assertEquals(List.of("new 1", "new 2"), query(plainCopy, READ), "control: copying the file loses it");

            Path complete = tempDir.resolve("complete.db");
            DatabaseCopy.toSingleFile(new Database(source), complete);
            assertFalse(Files.exists(wal(complete)));
            assertEquals(List.of("delete"), query(complete, "PRAGMA journal_mode"), "complete without a -wal file");
            assertEquals(List.of("new 1", "new 2", "only in the -wal file"), query(complete, READ));
        }
    }

    @Test
    void recordsThatAreNotCommittedYetAreNotCopied() throws Exception {
        try (Connection writer = open(source)) {
            execute(writer, "BEGIN IMMEDIATE");
            execute(writer, "INSERT INTO notes VALUES (?)", "not committed");

            copy(source, target);
            execute(writer, "ROLLBACK");
        }
        assertEquals(List.of("new 1", "new 2"), query(target, READ));
    }

    @Test
    void aTargetThatAnotherProgramIsWritingToIsLeftAlone() throws Exception {
        try (Connection other = open(target)) {
            execute(other, "BEGIN IMMEDIATE");
            execute(other, "INSERT INTO notes VALUES (?)", "from the other program");

            SQLException e = assertThrows(SQLException.class, () -> copy(source, target));
            assertTrue(SqlErrors.isBusy(e));

            execute(other, "COMMIT");
        }
        assertEquals(List.of("from the other program", "old"), query(target, READ), "nothing of either side is lost");
    }

    @Test
    void aTargetThatAnotherProgramIsReadingIsLeftAlone() throws Exception {
        byte[] before = Files.readAllBytes(target);
        try (Connection other = open(target)) {
            execute(other, "BEGIN");
            assertEquals(List.of("old"), query(other, READ));

            SQLException e = assertThrows(SQLException.class, () -> copy(source, target));
            assertTrue(SqlErrors.isBusy(e));
            assertEquals(List.of("old"), query(other, READ), "the reader sees no change either");
        }
        assertEquals(-1, Arrays.mismatch(before, Files.readAllBytes(target)), "not one byte was changed");
    }

    @Test
    void aSourceThatStaysLockedIsAnErrorAndNotAnEmptyCopy() throws Exception {
        try (Connection other = open(source); Connection reader = open(source)) {
            execute(other, "BEGIN EXCLUSIVE");
            query(reader, "PRAGMA busy_timeout = 1"); // only to keep the test short; the driver waits 3 seconds

            SQLException e = assertThrows(SQLException.class, () -> DatabaseCopy.copy(reader, target));
            assertTrue(SqlErrors.isBusy(e));
        }
        assertEquals(List.of("old"), query(target, READ));
    }

    @Test
    void aTargetInWalModeIsReplacedToo() throws Exception {
        try (Connection idle = open(target)) {
            query(idle, "PRAGMA journal_mode = WAL");
            execute(idle, "INSERT INTO notes VALUES (?)", "old, only in the -wal file");

            copy(source, target);

            assertEquals(List.of("new 1", "new 2"), query(idle, READ), "a connection that was idle sees the new content");
        }
        assertFalse(Files.exists(wal(target)), "SQLite removed the -wal file when the last connection was closed");
        assertEquals(List.of("new 1", "new 2"), query(target, READ));
        assertEquals(List.of("ok"), query(target, "PRAGMA integrity_check"));
    }

    @Test
    void aTargetThatCannotBeWrittenIsAnErrorAndUnchanged() throws Exception {
        byte[] before = Files.readAllBytes(target);
        assertTrue(target.toFile().setReadOnly());
        try {
            SQLException e = assertThrows(SQLException.class, () -> copy(source, target));
            assertFalse(SqlErrors.isBusy(e));
        } finally {
            assertTrue(target.toFile().setWritable(true)); // so that the temporary folder can be deleted
        }
        assertEquals(-1, Arrays.mismatch(before, Files.readAllBytes(target)));
        assertThrows(SQLException.class, () -> copy(source, tempDir.resolve("no such folder").resolve("x.db")));
    }
}
