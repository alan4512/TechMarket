package kg.ecla.techmarket.util;

import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.layout.Pane;

/**
 * Cards side by side in columns of equal width. When the window is too narrow for all of them, they continue in
 * more rows instead of being squeezed until their texts are cut off. The cards are spread evenly (five cards become
 * 3 + 2, not 4 + 1) and every row fills the whole width.
 */
public final class CardGrid extends Pane {

    private double gap = 16;
    private double minColumnWidth = 200;

    public double getGap() {
        return gap;
    }

    public void setGap(double gap) {
        this.gap = gap;
        requestLayout();
    }

    public double getMinColumnWidth() {
        return minColumnWidth;
    }

    /** A column is never narrower than this, nor than the widest minimum width of a card. */
    public void setMinColumnWidth(double minColumnWidth) {
        this.minColumnWidth = minColumnWidth;
        requestLayout();
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL; // the height depends on how many rows the width leads to
    }

    @Override
    protected double computeMinWidth(double height) {
        return horizontalInsets() + columnWidthNeeded();
    }

    @Override
    protected double computePrefWidth(double height) {
        int cards = getManagedChildren().size();
        return horizontalInsets() + cards * columnWidthNeeded() + Math.max(0, cards - 1) * gap;
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    @Override
    protected double computePrefHeight(double width) {
        double inner = (width < 0 ? prefWidth(-1) : width) - horizontalInsets();
        List<List<Node>> rows = rows(inner);
        double height = Math.max(0, rows.size() - 1) * gap;
        for (List<Node> row : rows) {
            height += rowHeight(row, columnWidth(row, inner));
        }
        return getInsets().getTop() + height + getInsets().getBottom();
    }

    @Override
    protected void layoutChildren() {
        Insets insets = getInsets();
        double inner = getWidth() - horizontalInsets();
        double y = insets.getTop();
        for (List<Node> row : rows(inner)) {
            double columnWidth = columnWidth(row, inner);
            double height = rowHeight(row, columnWidth);
            for (int i = 0; i < row.size(); i++) {
                double x = snapPositionX(insets.getLeft() + i * (columnWidth + gap));
                double right = snapPositionX(insets.getLeft() + i * (columnWidth + gap) + columnWidth);
                row.get(i).resizeRelocate(x, snapPositionY(y), right - x, height);
            }
            y += height + gap;
        }
    }

    private List<List<Node>> rows(double width) {
        List<Node> cards = getManagedChildren();
        List<List<Node>> rows = new ArrayList<>();
        if (cards.isEmpty()) {
            return rows;
        }
        int fitting = Math.max(1, (int) ((width + gap) / (columnWidthNeeded() + gap)));
        int count = Math.ceilDiv(cards.size(), fitting);
        int start = 0;
        for (int i = 0; i < count; i++) {
            int end = start + cards.size() / count + (i < cards.size() % count ? 1 : 0);
            rows.add(cards.subList(start, end));
            start = end;
        }
        return rows;
    }

    private double columnWidthNeeded() {
        return getManagedChildren().stream().mapToDouble(card -> card.minWidth(-1)).reduce(minColumnWidth, Math::max);
    }

    private double columnWidth(List<Node> row, double width) {
        return (width - (row.size() - 1) * gap) / row.size();
    }

    private double rowHeight(List<Node> row, double columnWidth) {
        return snapSizeY(row.stream().mapToDouble(card -> card.prefHeight(columnWidth)).max().orElse(0));
    }

    private double horizontalInsets() {
        return getInsets().getLeft() + getInsets().getRight();
    }
}
