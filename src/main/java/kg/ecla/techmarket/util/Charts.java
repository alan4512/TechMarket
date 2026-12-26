package kg.ecla.techmarket.util;

import java.util.function.Function;

import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;

/** What the charts of the Dashboard and of the Reports page have in common. */
public final class Charts {

    private static final Duration DELAY = Duration.millis(120);

    /** With few months in a chart, its bars would otherwise become wide blocks. */
    private static final double MAX_BAR_WIDTH = 24;
    private static final double MIN_GAP = 4;

    private Charts() {
    }

    /** Leaves so much room between the bars that none is wider than {@link #MAX_BAR_WIDTH}. */
    public static void limitBarWidth(BarChart<String, Number> chart) {
        ((CategoryAxis) chart.getXAxis()).categorySpacingProperty().addListener((obs, old, spacing) ->
                chart.setCategoryGap(Math.max(MIN_GAP, spacing.doubleValue() - MAX_BAR_WIDTH)));
    }

    /**
     * Shows the exact value of a bar or a point while the mouse is over it. Call after the data was set: the
     * chart creates the node of a value at that moment.
     */
    public static void installTooltips(XYChart<String, Number> chart, Function<Number, String> format) {
        for (XYChart.Series<String, Number> series : chart.getData()) {
            for (XYChart.Data<String, Number> value : series.getData()) {
                Tooltip tooltip = new Tooltip(format.apply(value.getYValue()) + "\n" + value.getXValue());
                tooltip.setShowDelay(DELAY);
                Tooltip.install(value.getNode(), tooltip);
            }
        }
    }
}
