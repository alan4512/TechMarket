package kg.ecla.techmarket.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link Database#exclusively}: how the app gets its own connections out of the way before a restore. */
class DatabaseTest {

    private static final Duration PATIENCE = Duration.ofSeconds(10);
    private static final Duration SHORT = Duration.ofMillis(150);

    @TempDir Path tempDir;
    private Database database;
    private ExecutorService otherThread;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("exclusive.db"));
        database.initSchema();
        otherThread = Executors.newSingleThreadExecutor();
    }

    @AfterEach
    void tearDown() {
        otherThread.shutdownNow();
    }

    private static List<String> tableCount(Connection c) throws SQLException {
        return DatabaseContent.query(c, "SELECT count(*) FROM sqlite_schema WHERE type = 'table' AND name = 'orders'");
    }

    @Test
    void theWorkWaitsForAConnectionOfAnotherThreadToClose() throws Exception {
        CountDownLatch opened = new CountDownLatch(1);
        AtomicBoolean finished = new AtomicBoolean();
        Future<?> reader = otherThread.submit(() -> {
            try (Connection c = database.getConnection()) {
                opened.countDown();
                Thread.sleep(300);
                tableCount(c); // still works: the connection was not cut off
                finished.set(true);
            }
            return null;
        });
        assertTrue(opened.await(10, TimeUnit.SECONDS));

        boolean finishedBeforeTheWork = database.exclusively(PATIENCE, finished::get);

        assertTrue(finishedBeforeTheWork);
        reader.get(10, TimeUnit.SECONDS);
    }

    @Test
    void theWorkDoesNotStartWhileAConnectionStaysOpen() throws Exception {
        AtomicBoolean worked = new AtomicBoolean();
        try (Connection open = database.getConnection()) {
            SQLException e = assertThrows(SQLException.class, () -> database.exclusively(SHORT, () -> {
                worked.set(true);
                return null;
            }));

            assertTrue(SqlErrors.isBusy(e));
            assertFalse(worked.get());
            assertEquals(List.of("1"), tableCount(open), "the open connection still works");
        }
        assertEquals("done", database.exclusively(SHORT, () -> "done"), "and once it is closed, the work can run");
    }

    @Test
    void duringTheWorkOnlyItsOwnThreadGetsAConnection() throws Exception {
        List<String> own = database.exclusively(PATIENCE, () -> {
            Future<Throwable> other = otherThread.submit(() ->
                    assertThrows(SQLException.class, () -> database.getConnection().close()));
            try {
                assertTrue(SqlErrors.isBusy((SQLException) other.get(10, TimeUnit.SECONDS)));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            try (Connection c = database.getConnection()) {
                return tableCount(c);
            }
        });

        assertEquals(List.of("1"), own);
        assertEquals(List.of("1"), otherThread.submit(() -> {
            try (Connection c = database.getConnection()) {
                return tableCount(c);
            }
        }).get(10, TimeUnit.SECONDS), "after the work everything is as before");
    }

    @Test
    void twoThreadsCannotHaveTheDatabaseForThemselvesAtTheSameTime() throws Exception {
        String result = database.exclusively(PATIENCE, () -> {
            Future<Throwable> other = otherThread.submit(() ->
                    assertThrows(SQLException.class, () -> database.exclusively(SHORT, () -> "second")));
            try {
                assertTrue(SqlErrors.isBusy((SQLException) other.get(10, TimeUnit.SECONDS)));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            return "first";
        });

        assertEquals("first", result);
    }

    @Test
    void afterFailedWorkTheDatabaseIsOpenToEveryoneAgain() throws Exception {
        assertThrows(SQLException.class, () -> database.exclusively(PATIENCE, () -> {
            throw new SQLException("failed on purpose");
        }));

        assertEquals(List.of("1"), otherThread.submit(() -> {
            try (Connection c = database.getConnection()) {
                return tableCount(c);
            }
        }).get(10, TimeUnit.SECONDS));
        assertEquals("next", database.exclusively(PATIENCE, () -> "next"));
    }
}
