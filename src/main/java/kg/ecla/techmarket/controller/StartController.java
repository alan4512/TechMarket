package kg.ecla.techmarket.controller;

import java.sql.SQLException;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

import kg.ecla.techmarket.db.SqliteInfo;

/** Controller of the Phase 1 start window: shows runtime versions. */
public class StartController {

    @FXML private Label javaLabel;
    @FXML private Label javafxLabel;
    @FXML private Label sqliteLabel;

    @FXML
    private void initialize() {
        javaLabel.setText("Java " + Runtime.version());
        javafxLabel.setText("JavaFX " + System.getProperty("javafx.runtime.version"));
        try {
            sqliteLabel.setText("SQLite " + SqliteInfo.engineVersion());
        } catch (SQLException e) {
            sqliteLabel.setText("SQLite driver error: " + e.getMessage());
        }
    }
}
