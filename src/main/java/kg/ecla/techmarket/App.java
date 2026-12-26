package kg.ecla.techmarket;

import javafx.application.Application;
import javafx.geometry.Dimension2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.LanguageService;
import kg.ecla.techmarket.util.Alerts;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/** JavaFX application entry point. */
public class App extends Application {

    /** Sizes of the whole window, with its title bar. */
    static final Dimension2D START_SIZE = new Dimension2D(1256, 820);
    static final Dimension2D MIN_SIZE = new Dimension2D(1000, 650);

    @Override
    public void start(Stage stage) {
        try {
            Database database = new Database(Database.defaultPath());
            new LanguageService(database.file()).start(); // first, for the message below
            AppContext.initialize(database);
        } catch (RuntimeException e) {
            Alerts.error(null, Messages.get("app.databaseUnavailable", e.getMessage()));
            return;
        }
        Scene scene = new Scene(new StackPane());
        Navigator.applyTheme(scene);
        Navigator.init(scene);
        Navigator.showStart();

        stage.setTitle("TechMarket");
        stage.setScene(scene);
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Dimension2D size = within(screen, START_SIZE);
        stage.setWidth(size.getWidth());
        stage.setHeight(size.getHeight());
        Dimension2D minSize = within(screen, MIN_SIZE);
        stage.setMinWidth(minSize.getWidth());
        stage.setMinHeight(minSize.getHeight());
        stage.show();
    }

    /**
     * The size, or less if the screen has no room for it. A laptop with a scale of 150 % often has only about
     * 1280 x 700 points; a higher window would hide its title bar and the "Logout" button behind the edges.
     */
    static Dimension2D within(Rectangle2D screen, Dimension2D size) {
        return new Dimension2D(Math.min(size.getWidth(), screen.getWidth()),
                Math.min(size.getHeight(), screen.getHeight()));
    }

    @Override
    public void stop() {
        Session.clear(); // wipe the encryption key even if the user closes the window without logging out
    }

    public static void main(String[] args) {
        launch(args);
    }
}
