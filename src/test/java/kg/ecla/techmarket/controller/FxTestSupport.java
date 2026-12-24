package kg.ecla.techmarket.controller;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;

/** Starts JavaFX once per test JVM and runs code on the JavaFX thread. No window is ever shown. */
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
}
