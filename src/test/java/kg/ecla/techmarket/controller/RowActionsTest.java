package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import kg.ecla.techmarket.util.RowActions;

/** The shared row behaviour of the Products and Categories tables: buttons, keys and double-click. */
class RowActionsTest {

    private final List<String> calls = new ArrayList<>();
    private TableView<String> table;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        table = onFx(() -> {
            TableView<String> t = new TableView<>(FXCollections.observableArrayList("Laptops", "Phones"));
            TableColumn<String, String> name = new TableColumn<>("Name");
            name.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue()));
            TableColumn<String, String> actions = new TableColumn<>("Actions");
            t.getColumns().setAll(List.of(name, actions));
            RowActions.install(t, actions, item -> calls.add("edit " + item), item -> calls.add("delete " + item));
            // Rows and cells only exist after CSS and layout, so attach the table to a (never shown) scene.
            new Scene(t, 600, 300);
            t.applyCss();
            t.layout();
            return t;
        });
    }

    @Test
    void rowButtonsActOnTheirOwnRow() throws Exception {
        runFx(() -> button("edit-action", "Phones").fire());
        runFx(() -> button("delete-action", "Laptops").fire());
        assertEquals(List.of("edit Phones", "delete Laptops"), calls);
    }

    @Test
    void enterEditsAndDeleteKeyDeletesTheSelectedRow() throws Exception {
        runFx(() -> press(KeyCode.DELETE));
        assertEquals(List.of(), calls, "nothing happens without a selected row");

        runFx(() -> {
            table.getSelectionModel().select("Phones");
            press(KeyCode.ENTER);
            press(KeyCode.DELETE);
            press(KeyCode.A);
        });
        assertEquals(List.of("edit Phones", "delete Phones"), calls);
    }

    @Test
    void doubleClickEditsButSingleClickDoesNot() throws Exception {
        runFx(() -> click(row("Laptops"), 1));
        assertEquals(List.of(), calls);
        runFx(() -> click(row("Laptops"), 2));
        assertEquals(List.of("edit Laptops"), calls);
    }

    private void press(KeyCode code) {
        FxTestSupport.pressKey(table, code);
    }

    private static void click(Node target, int clickCount) {
        Event.fireEvent(target, new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY,
                clickCount, false, false, false, false, false, false, false, false, false, true, null));
    }

    private TableRow<?> row(String item) {
        for (Node node : table.lookupAll(".table-row-cell")) {
            if (node instanceof TableRow<?> row && item.equals(row.getItem())) {
                return row;
            }
        }
        throw new AssertionError("No row for " + item);
    }

    private Button button(String styleClass, String item) {
        return FxTestSupport.rowButton(table, styleClass, item::equals);
    }
}
