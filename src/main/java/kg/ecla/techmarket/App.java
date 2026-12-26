package kg.ecla.techmarket;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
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
        Scene scene = new Scene(new StackPane(), 1240, 780);
        Navigator.applyTheme(scene);
        Navigator.init(scene);
        Navigator.showStart();

        stage.setTitle("TechMarket");
        stage.setMinWidth(1000);
        stage.setMinHeight(650);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        Session.clear(); // wipe the encryption key even if the user closes the window without logging out
    }

    public static void main(String[] args) {
        launch(args);
    }
}
