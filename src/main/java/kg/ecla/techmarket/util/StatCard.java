package kg.ecla.techmarket.util;

import javafx.beans.DefaultProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * A card with one figure: a caption and an icon, the value, and optionally a line that explains the value.
 * The value label is written in FXML inside the card, so that the controller can have it by its fx:id.
 */
@DefaultProperty("value")
public final class StatCard extends VBox {

    private final Label caption = new Label();
    private final Icon icon = new Icon();
    private final Label hint = new Label();
    private Label value;

    public StatCard() {
        getStyleClass().addAll("card", "stat-card");
        caption.getStyleClass().add("stat-caption");
        caption.setWrapText(true);
        caption.setMinHeight(USE_PREF_SIZE);
        caption.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(caption, Priority.ALWAYS);
        StackPane tile = new StackPane(icon);
        tile.getStyleClass().add("icon-tile");
        HBox top = new HBox(8, caption, tile);
        top.setAlignment(Pos.TOP_LEFT);
        // Pushes the values of cards in one row to the same height when only some captions need two lines.
        Region space = new Region();
        setVgrow(space, Priority.ALWAYS);
        hint.getStyleClass().add("tiny-muted");
        hint.setWrapText(true);
        hint.setMinHeight(USE_PREF_SIZE);
        hint.visibleProperty().bind(hint.textProperty().isNotEmpty());
        hint.managedProperty().bind(hint.visibleProperty());
        getChildren().addAll(top, space, hint);
    }

    public Label getValue() {
        return value;
    }

    /** The label is never narrower than its text: the grid then uses fewer columns instead of cutting an amount. */
    public void setValue(Label label) {
        getChildren().remove(value);
        value = label;
        value.getStyleClass().add("stat-value");
        value.setMinWidth(USE_PREF_SIZE);
        getChildren().add(getChildren().size() - 1, value);
    }

    public String getCaption() {
        return caption.getText();
    }

    public void setCaption(String text) {
        caption.setText(text);
    }

    public String getHint() {
        return hint.getText();
    }

    public void setHint(String text) {
        hint.setText(text);
    }

    public Icon.Symbol getSymbol() {
        return icon.getSymbol();
    }

    public void setSymbol(Icon.Symbol symbol) {
        icon.setSymbol(symbol);
    }
}
