package kg.ecla.techmarket.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

/** Page shown for modules that are scheduled for a later development phase. */
public class ModulePlaceholderController {

    @FXML private Label titleLabel;
    @FXML private Label messageLabel;

    public void setTitle(String title) {
        titleLabel.setText(title);
        messageLabel.setText("The " + title + " module is built in the next development phase.");
    }
}
