package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;

import javafx.collections.FXCollections;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.text.Text;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import kg.ecla.techmarket.util.Navigator;
import kg.ecla.techmarket.util.RowActions;

/** The colours that controls really get from app.css together with the default theme of JavaFX. */
class ThemeOnControlsTest {

    private static final Color TEXT = Color.web("#F5F5F5");
    private static final Color CARD = Color.web("#202020");

    private TextField field;
    private TableView<String> table;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        runFx(() -> {
            field = new TextField("Typed text");
            table = new TableView<>(FXCollections.observableArrayList("Laptops", "Phones"));
            TableColumn<String, String> status = new TableColumn<>("Status");
            status.setCellFactory(column -> new BadgeCell());
            TableColumn<String, String> actions = new TableColumn<>("Actions");
            table.getColumns().setAll(List.of(status, actions));
            RowActions.install(table, actions, item -> { }, item -> { });

            Scene scene = new Scene(new VBox(field, table), 600, 400);
            Navigator.applyTheme(scene);
            table.getSelectionModel().select("Phones");
            scene.getRoot().applyCss();
            scene.getRoot().layout();
        });
    }

    @Test
    void typedTextHasTheTextColourOfTheTheme() throws Exception {
        assertEquals(TEXT, onFx(() -> ((Text) field.lookup(".text")).getFill()));
    }

    @Test
    void theSelectionDoesNotSwallowTheOutlineOfTheRowActions() throws Exception {
        Paint outlineOfFields = onFx(() -> outline(field));
        for (String action : List.of("edit-action", "delete-action")) {
            assertEquals(outlineOfFields, onFx(() -> outline(button(action, "Phones"))), action);
            assertNotEquals(outlineOfFields, onFx(() -> outline(button(action, "Laptops"))), action);
        }
    }

    @Test
    void theSelectionDoesNotSwallowABadge() throws Exception {
        assertEquals(CARD, onFx(() -> badgeColour("Phones")));
        assertNotEquals(CARD, onFx(() -> badgeColour("Laptops")));
    }

    private static Paint outline(Region region) {
        return region.getBorder().getStrokes().get(0).getTopStroke();
    }

    private Region button(String styleClass, String item) {
        return FxTestSupport.rowButton(table, styleClass, item::equals);
    }

    private Paint badgeColour(String item) {
        return table.lookupAll(".badge").stream()
                .filter(node -> node.getParent() instanceof BadgeCell cell && item.equals(cell.getTableRow().getItem()))
                .map(node -> ((Region) node).getBackground().getFills().get(0).getFill())
                .findFirst().orElseThrow();
    }

    /** Shows the same badge as a product with a low stock. */
    private static final class BadgeCell extends TableCell<String, String> {
        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            TableRow<String> row = getTableRow();
            if (row == null || row.getItem() == null) {
                setGraphic(null);
                return;
            }
            Label badge = new Label("Low stock");
            badge.getStyleClass().addAll("badge", "badge-warn");
            setGraphic(badge);
        }
    }
}
