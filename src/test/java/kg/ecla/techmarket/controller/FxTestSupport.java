package kg.ecla.techmarket.controller;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * Starts JavaFX once per test JVM and runs code on the JavaFX thread. No window is ever shown.
 * Also finds row buttons and sends key presses, for the table tests.
 */
final class FxTestSupport {

    @FunctionalInterface
    interface FxCall<T> {
        T call() throws Exception;
    }

    @FunctionalInterface
    interface FxRun {
        void run() throws Exception;
    }

    private FxTestSupport() {
    }

    static void startFx() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
        } catch (IllegalStateException alreadyRunning) {
            started.countDown();
        }
        if (!started.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("JavaFX did not start");
        }
        Platform.setImplicitExit(false);
    }

    /** Runs on the JavaFX thread and returns the result; assertion errors are re-thrown unchanged. */
    static <T> T onFx(FxCall<T> action) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(action.call());
            } catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
        try {
            return result.get(10, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            if (e.getCause() instanceof Exception exception) {
                throw exception;
            }
            throw e;
        }
    }

    static void runFx(FxRun action) throws Exception {
        onFx(() -> {
            action.run();
            return null;
        });
    }

    /**
     * Waits for the queries that Async.run started. One that opened the database after JUnit had deleted it would
     * create the file again, and the temporary folder could not be removed.
     */
    static void waitForBackgroundWork() throws InterruptedException {
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if ("techmarket-worker".equals(thread.getName())) {
                thread.join(15_000);
            }
        }
    }

    /**
     * The button with this style class (for example {@code edit-action}) in the table row whose item matches.
     * Cells only exist after the table had CSS and layout, so call this on the JavaFX thread after that.
     */
    static Button rowButton(TableView<?> table, String styleClass, Predicate<Object> rowItem) {
        for (Node node : table.lookupAll("." + styleClass)) {
            Node parent = node;
            while (parent != null && !(parent instanceof TableCell)) {
                parent = parent.getParent();
            }
            if (parent instanceof TableCell<?, ?> cell && cell.getTableRow() != null
                    && rowItem.test(cell.getTableRow().getItem())) {
                return (Button) node;
            }
        }
        throw new AssertionError("No ." + styleClass + " button in a matching row");
    }

    /** Sends a key press to the node, as the keyboard would when it has the focus. Call on the JavaFX thread. */
    static void pressKey(Node target, KeyCode code) {
        Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }
}
