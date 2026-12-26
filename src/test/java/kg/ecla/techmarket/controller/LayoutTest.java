package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.util.CardGrid;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Language;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;
import kg.ecla.techmarket.util.PseudoLanguage;
import kg.ecla.techmarket.util.TableCells;

/** The layout at the size the app starts with and at its smallest size: nothing is cut off or squeezed. */
class LayoutTest {

    @TempDir static Path tempDir;
    private static AllScreens screens;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
        screens = new AllScreens(tempDir);
    }

    @AfterEach
    void cleanup() throws Exception {
        FxTestSupport.waitForBackgroundWork();
        PseudoLanguage.backToEnglish();
        Session.clear();
    }

    @ParameterizedTest
    @EnumSource
    void noTextIsCutOffAtTheStartSizeOfTheWindow(Language language) throws Exception {
        Messages.use(language);
        assertEquals(Set.of(), cutTexts(1240, 780));
    }

    @ParameterizedTest
    @EnumSource
    void noTextIsCutOffAtTheSmallestSizeOfTheWindow(Language language) throws Exception {
        Messages.use(language);
        assertEquals(Set.of(), cutTexts(1000, 650));
    }

    @Test
    void longerTextsOfATranslationFitToo() throws Exception {
        PseudoLanguage.useLongerTexts();
        assertEquals(Set.of(), cutTexts(1240, 780));
    }

    private Set<String> cutTexts(double width, double height) throws Exception {
        Set<String> cut = new TreeSet<>();
        int[] seen = {0};
        screens.visit(width, height, (name, root, title) -> AllScreens.walk(root, node -> {
            // A page can be scrolled, but the sign-in screens cannot, and a dialog must fit a laptop screen.
            double lowest = title == null ? height : 700;
            if ((node == root || node.getStyleClass().contains("primary-button") && root.getStyleClass().contains("auth-root"))
                    && node.localToScene(node.getBoundsInLocal()).getMaxY() > lowest) {
                cut.add(name + ": " + node + " reaches down to " + node.localToScene(node.getBoundsInLocal()).getMaxY());
            }
            if (node instanceof Labeled labeled && labeled.getText() != null && !labeled.getText().isBlank()
                    && labeled.getContentDisplay() != ContentDisplay.GRAPHIC_ONLY) {
                seen[0]++;
                for (Node child : labeled.getChildrenUnmodifiable()) {
                    if (child instanceof Text text && !text.getText().equals(labeled.getText())) {
                        cut.add(name + ": \"" + labeled.getText() + "\" is shown as \"" + text.getText() + "\"");
                    }
                }
            }
            if (node instanceof TextField field && field.getPromptText() != null) {
                Text prompt = new Text(field.getPromptText());
                prompt.setFont(field.getFont());
                double needed = prompt.getLayoutBounds().getWidth();
                double room = field.getWidth() - field.getInsets().getLeft() - field.getInsets().getRight();
                if (needed > room) {
                    cut.add(name + ": the prompt \"" + field.getPromptText() + "\" needs " + needed + " of " + room);
                }
            }
            if (node instanceof TableView<?> table) {
                double columns = table.getColumns().stream().mapToDouble(TableColumn::getWidth).sum();
                if (columns > table.getWidth() + 1) {
                    cut.add(name + ": the columns of #" + table.getId() + " need " + columns + " of " + table.getWidth());
                }
            }
        }));
        assertTrue(seen[0] > 500, "the screens were filled: " + seen[0] + " texts");
        return cut;
    }

    /** The screens above show only today; the names of other months are longer. */
    @Test
    void everyDateOfTheYearFitsItsColumn() throws Exception {
        screens.main(1000, 650);
        for (Language language : Language.values()) {
            Messages.use(language);
            everyDateFits(language);
        }
    }

    private static void everyDateFits(Language language) throws Exception {
        for (String page : List.of("orders.fxml #orderTable #dateColumn", "dashboard.fxml #ordersTable #orderDateColumn")) {
            String[] parts = page.split(" ");
            double room = onFx(() -> {
                Parent screen = Navigator.load(Navigator.loader(parts[0]));
                Navigator.applyTheme(new Scene(screen));
                screen.applyCss();
                TableView<?> table = (TableView<?>) screen.lookup(parts[1]);
                return table.getColumns().stream().filter(c -> parts[2].equals("#" + c.getId())).findFirst()
                        .orElseThrow().getMinWidth() - 16; // the padding of a cell
            });
            for (int month = 1; month <= 12; month++) {
                Text date = new Text(Format.date(LocalDate.of(2026, month, 28)));
                date.setFont(Font.font(language == Language.ZH ? "Microsoft YaHei UI" : "Segoe UI", 14));
                double width = date.getLayoutBounds().getWidth();
                assertTrue(width <= room, date.getText() + " needs " + width + " of " + room + " on " + parts[0]);
            }
        }
    }

    @Test
    void theSidebarShowsOnlyIconsWithTooltipsInANarrowWindow() throws Exception {
        assertEquals("232 wide, texts, no tooltip", sidebar(screens.main(1240, 780)));
        assertEquals("72 wide, icons, tooltip Orders", sidebar(screens.main(1000, 650)));
    }

    private static String sidebar(Parent main) throws Exception {
        return onFx(() -> {
            ToggleButton orders = (ToggleButton) main.lookup("#navOrders");
            boolean icons = orders.getContentDisplay() == ContentDisplay.GRAPHIC_ONLY;
            assertEquals(!icons, main.lookup("#brandText").isVisible());
            assertEquals(!icons, main.lookup("#userNameLabel").getParent().isVisible());
            return Math.round(((Region) main.lookup("#sidebar")).getWidth()) + " wide, "
                    + (icons ? "icons" : "texts") + ", "
                    + (orders.getTooltip() == null ? "no tooltip" : "tooltip " + orders.getTooltip().getText());
        });
    }

    @Test
    void theConfirmationIsAsWideAsItsTextAndALongOneWraps() throws Exception {
        screens.main(1000, 650);
        StackPane page = onFx(() -> (StackPane) Navigator.load(Navigator.loader("products.fxml")));
        runFx(() -> {
            Navigator.applyTheme(new Scene(page, 900, 600));
            ((Label) page.lookup("#statusLabel")).setText("Product added");
        });
        assertEquals("one line, 100 to 200 wide", confirmation(page));
        runFx(() -> ((Label) page.lookup("#statusLabel")).setText("A long name ".repeat(20).strip()));
        assertEquals("more lines, 800 to 900 wide", confirmation(page));
    }

    private static String confirmation(StackPane page) throws Exception {
        return onFx(() -> {
            page.applyCss();
            page.layout();
            Label label = (Label) page.lookup("#statusLabel");
            int hundreds = (int) label.getWidth() / 100;
            return (label.getHeight() < 50 ? "one line, " : "more lines, ")
                    + hundreds * 100 + " to " + (hundreds + 1) * 100 + " wide";
        });
    }

    @Test
    void cardsContinueInEvenRowsInsteadOfBeingSqueezed() {
        assertEquals(List.of("0 0 184", "200 0 184", "400 0 184", "600 0 184", "800 0 184"), cards(984, 5, 0));
        assertEquals(List.of("0 0 280", "296 0 280", "592 0 280", "0 116 428", "444 116 428"), cards(872, 5, 0));
        assertEquals(List.of("0 0 300", "0 116 300"), cards(300, 2, 0));
        // A card with a long figure, such as a revenue of millions, widens the columns for all.
        assertEquals(List.of("0 0 442", "458 0 442", "0 116 442", "458 116 442"), cards(900, 4, 300));
    }

    /** Position and width of each card of a grid with columns of at least 165, and the height it asks for. */
    private static List<String> cards(double width, int count, double minWidthOfTheLast) {
        CardGrid grid = new CardGrid();
        grid.setMinColumnWidth(165);
        for (int i = 0; i < count; i++) {
            Region card = new Region();
            card.setPrefSize(50, 100);
            card.setMinWidth(i == count - 1 ? minWidthOfTheLast : 0);
            grid.getChildren().add(card);
        }
        double height = grid.prefHeight(width);
        grid.resize(width, height);
        grid.layout();
        Region last = (Region) grid.getChildren().get(count - 1);
        assertEquals(height, last.getLayoutY() + last.getHeight(), 0.01, "the grid is as high as its rows");
        return grid.getChildren().stream()
                .map(c -> Math.round(c.getLayoutX()) + " " + Math.round(c.getLayoutY()) + " "
                        + Math.round(((Region) c).getWidth())).toList();
    }

    @Test
    void longHeadingsWidenTheirColumnsAndTheOthersGiveWay() throws Exception {
        TableView<String> table = onFx(() -> {
            TableView<String> t = new TableView<>();
            t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
            t.getColumns().setAll(List.of(column("Name", 500), column("A heading that is very long", 40), column("Price", 100)));
            t.getColumns().get(2).getStyleClass().add("numeric");
            TableCells.fitHeadings(t);
            Scene scene = new Scene(new StackPane(t), 500, 200);
            Navigator.applyTheme(scene);
            return t;
        });
        for (int i = 0; i < 2; i++) {
            runFx(() -> {
                table.getScene().getRoot().applyCss();
                table.getScene().getRoot().layout();
            });
        }
        List<Double> widths = onFx(() -> table.getColumns().stream().map(TableColumn::getWidth).toList());
        assertTrue(widths.get(1) > 170, "the long heading fits: " + widths);
        assertEquals(500, widths.stream().mapToDouble(w -> w).sum(), 2, "all columns fit the table: " + widths);
    }

    private static TableColumn<String, String> column(String heading, double width) {
        TableColumn<String, String> column = new TableColumn<>(heading);
        column.setPrefWidth(width);
        return column;
    }
}
