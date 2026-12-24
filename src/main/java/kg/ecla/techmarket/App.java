package kg.ecla.techmarket;

import java.io.IOException;
import java.util.Objects;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** JavaFX application entry point. */
public class App extends Application {

    private static final String BASE = "/kg/ecla/techmarket/";

    @Override
    public void start(Stage stage) throws IOException {
        Parent root = FXMLLoader.load(Objects.requireNonNull(
                App.class.getResource(BASE + "fxml/start.fxml"), "start.fxml not found"));
        Scene scene = new Scene(root, 960, 600);
        scene.getStylesheets().add(Objects.requireNonNull(
                App.class.getResource(BASE + "css/app.css"), "app.css not found").toExternalForm());

        stage.setTitle("TechMarket");
        stage.setMinWidth(800);
        stage.setMinHeight(500);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
