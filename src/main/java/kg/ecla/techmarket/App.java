package kg.ecla.techmarket;

import java.util.Objects;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.util.Navigator;

/** JavaFX application entry point. */
public class App extends Application {

    private static final String CSS = "/kg/ecla/techmarket/css/app.css";

    @Override
    public void start(Stage stage) {
        try {
            AppContext.initialize(new Database(Database.defaultPath()));
        } catch (RuntimeException e) {
            new Alert(Alert.AlertType.ERROR, "Cannot open the database:\n" + e.getMessage()).showAndWait();
            return;
        }
        Scene scene = new Scene(new StackPane(), 1240, 780);
        scene.getStylesheets().add(Objects.requireNonNull(App.class.getResource(CSS), "app.css not found")
                .toExternalForm());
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
