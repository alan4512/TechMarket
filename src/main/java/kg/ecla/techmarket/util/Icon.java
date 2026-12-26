package kg.ecla.techmarket.util;

import javafx.scene.layout.Region;
import javafx.scene.shape.SVGPath;

/**
 * A line icon of 20 x 20 points, drawn for this app. The stylesheet gives it its colour ({@code .icon-line}).
 * In FXML: {@code <Icon symbol="ORDERS"/>}.
 */
public final class Icon extends Region {

    public enum Symbol {
        DASHBOARD("M3 3h5.5v6.5H3z M11.5 3H17v4h-5.5z M11.5 10H17v7h-5.5z M3 12.5h5.5V17H3z"),
        PRODUCTS("M10 2.5L16.5 6v8L10 17.5 3.5 14V6z M3.5 6L10 9.5 16.5 6 M10 9.5v8"),
        CATEGORIES("M3 3h6.2l7.6 7.6a1.5 1.5 0 0 1 0 2.1l-4.1 4.1a1.5 1.5 0 0 1-2.1 0L3 9.2z M6.4 7.4a1 1 0 1 0 0-2 1 1 0 0 0 0 2z"),
        CUSTOMERS("M7.5 9.5a3 3 0 1 0 0-6 3 3 0 0 0 0 6z M2 16.5a5.5 5.5 0 0 1 11 0 M13 3.8a3 3 0 0 1 0 5.4 M15 11.7a5.5 5.5 0 0 1 3 4.8"),
        ORDERS("M2 3h2.2l2 9.5h8.7l1.7-6.5H4.9 M7.4 17.2a1.1 1.1 0 1 0 0-2.2 1.1 1.1 0 0 0 0 2.2z M13.8 17.2a1.1 1.1 0 1 0 0-2.2 1.1 1.1 0 0 0 0 2.2z"),
        REPORTS("M3 3v14h14 M7 13.5v-3 M10.5 13.5v-7 M14 13.5V9"),
        SETTINGS("M3 6h6.5 M13.5 6H17 M11.5 8a2 2 0 1 0 0-4 2 2 0 0 0 0 4z M3 14h2.5 M9.5 14H17 M7.5 16a2 2 0 1 0 0-4 2 2 0 0 0 0 4z"),
        LOGOUT("M8 17H4.5A1.5 1.5 0 0 1 3 15.5v-11A1.5 1.5 0 0 1 4.5 3H8 M13 13.5l3.5-3.5L13 6.5 M16.5 10H8"),
        ADD("M10 4v12 M4 10h12"),
        EDIT("M3.5 16.5l.9-3.6L13 4.3a1.6 1.6 0 0 1 2.3 0l.4.4a1.6 1.6 0 0 1 0 2.3l-8.6 8.6z M11.5 5.8l2.7 2.7"),
        DELETE("M3.5 5.5h13 M8 5.5v-2h4v2 M5 5.5l.7 11h8.6l.7-11 M8.4 9v4.5 M11.6 9v4.5"),
        VIEW("M1.8 10S4.8 4.5 10 4.5 18.2 10 18.2 10 15.2 15.5 10 15.5 1.8 10 1.8 10z M10 12.4a2.4 2.4 0 1 0 0-4.8 2.4 2.4 0 0 0 0 4.8z"),
        CANCEL("M10 17.5a7.5 7.5 0 1 0 0-15 7.5 7.5 0 0 0 0 15z M7.4 7.4l5.2 5.2 M12.6 7.4l-5.2 5.2"),
        SEARCH("M9 15A6 6 0 1 0 9 3a6 6 0 0 0 0 12z M13.4 13.4L17 17"),
        REVENUE("M2.5 14.5l5-5 3.3 3.3 6.7-6.8 M13 6h4.5v4.5"),
        AVERAGE("M5 2.5h10v15l-2.5-1.7-2.5 1.7-2.5-1.7L5 17.5z M8 6.5h4 M8 10h4"),
        STOCK("M10 3l7.5 3.7L10 10.4 2.5 6.7z M2.5 10.3L10 14l7.5-3.7 M2.5 13.8l7.5 3.7 7.5-3.7"),
        DONE("M10 17.5a7.5 7.5 0 1 0 0-15 7.5 7.5 0 0 0 0 15z M6.7 10.2l2.3 2.3 4.4-4.8"),
        WARNING("M10 3l8 13.5H2z M10 8v4 M10 14.2v.1"),
        ERROR("M10 17.5a7.5 7.5 0 1 0 0-15 7.5 7.5 0 0 0 0 15z M10 6.3v4.5 M10 13.6v.1"),
        BACKUP("M10 3v9 M6.5 8.7l3.5 3.6 3.5-3.6 M3 13v2.5A1.5 1.5 0 0 0 4.5 17h11a1.5 1.5 0 0 0 1.5-1.5V13"),
        RESTORE("M3.2 4v4h4 M3.6 8A7 7 0 1 1 3 11.2"),
        LANGUAGE("M10 17.5a7.5 7.5 0 1 0 0-15 7.5 7.5 0 0 0 0 15z M2.5 10h15 M10 2.5c4.4 4.6 4.4 10.4 0 15 M10 2.5c-4.4 4.6-4.4 10.4 0 15");

        private final String path;

        Symbol(String path) {
            this.path = path;
        }
    }

    private static final double SIZE = 20;

    private final SVGPath line = new SVGPath();
    private Symbol symbol;

    /** For FXML, which sets the symbol afterwards. */
    public Icon() {
        getStyleClass().add("icon");
        line.getStyleClass().add("icon-line");
        // Not managed, so that every icon takes the same space whatever its shape is.
        line.setManaged(false);
        getChildren().add(line);
        setMinSize(SIZE, SIZE);
        setPrefSize(SIZE, SIZE);
        setMaxSize(SIZE, SIZE);
        setMouseTransparent(true);
    }

    public Icon(Symbol symbol) {
        this();
        setSymbol(symbol);
    }

    public Symbol getSymbol() {
        return symbol;
    }

    public void setSymbol(Symbol symbol) {
        this.symbol = symbol;
        line.setContent(symbol.path);
    }
}
