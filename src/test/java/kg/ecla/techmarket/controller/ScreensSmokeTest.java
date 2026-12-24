package kg.ecla.techmarket.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.util.Navigator;

/** Loads every FXML screen through the real Navigator to catch broken fx:id / controller wiring. */
class ScreensSmokeTest {

    @TempDir static Path tempDir;
    private static Scene scene;

    @BeforeAll
    static void startFx() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
        } catch (IllegalStateException alreadyRunning) {
            started.countDown();
        }
        assertTrue(started.await(10, TimeUnit.SECONDS));
        Database db = new Database(tempDir.resolve("smoke.db"));
        AppContext.initialize(db);
        try (Connection c = db.getConnection(); Statement st = c.createStatement()) {
            st.execute("INSERT INTO categories(name) VALUES ('Audio')");
            st.execute("INSERT INTO products(name, category_id, price, quantity, created_at) "
                    + "VALUES ('Headphones', 1, 99.5, 1, '2026-12-01')");
        }
        scene = onFx(() -> new Scene(new StackPane(), 1240, 780));
        Navigator.init(scene);
    }

    @AfterAll
    static void cleanup() {
        Session.clear();
    }

    @Test
    void authAndDashboardScreensLoad() throws Exception {
        Parent first = onFx(() -> { Navigator.showStart(); return scene.getRoot(); });
        assertNotNull(first.lookup("#confirmField"), "first run must open registration");

        AppContext.auth().register("admin", "password1".toCharArray(), "password1".toCharArray());
        Parent login = onFx(() -> { Navigator.showStart(); return scene.getRoot(); });
        assertNotNull(login.lookup("#loginButton"), "existing user must open login");

        AppContext.auth().login("admin", "password1".toCharArray());
        Parent main = onFx(() -> { Navigator.showMain(); return scene.getRoot(); });
        assertEquals("admin", ((Label) main.lookup("#userNameLabel")).getText());

        // Dashboard data is loaded on a background thread; wait until the card shows the real count.
        long deadline = System.currentTimeMillis() + 10_000;
        String products = "";
        String lowStock = "";
        while (System.currentTimeMillis() < deadline && !"1".equals(products)) {
            Thread.sleep(100);
            products = onFx(() -> dashboardLabel(main, "#productsValue").getText());
            lowStock = onFx(() -> dashboardLabel(main, "#lowStockValue").getText());
        }
        assertEquals("1", products);
        assertEquals("1", lowStock);
    }

    /** The dashboard is a ScrollPane; its content is only in the scene graph after skinning, so read it directly. */
    private static Label dashboardLabel(Parent main, String id) {
        StackPane host = (StackPane) main.lookup("#contentHost");
        ScrollPane page = (ScrollPane) host.getChildren().get(0);
        return (Label) page.getContent().lookup(id);
    }

    private static <T> T onFx(Supplier<T> action) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(action.get());
            } catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
        return result.get(10, TimeUnit.SECONDS);
    }
}
