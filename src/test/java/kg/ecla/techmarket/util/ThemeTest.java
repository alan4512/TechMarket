package kg.ecla.techmarket.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The dark theme in app.css: the agreed palette, all colours in one place, and texts that can be read. */
class ThemeTest {

    private static final Pattern VARIABLE = Pattern.compile("(-tm-[a-z-]+):\\s*([^;]+);");

    private final Map<String, String> colours = new HashMap<>();
    private String rules;

    @BeforeEach
    void readStylesheet() throws IOException {
        String css;
        try (InputStream in = URI.create(Navigator.stylesheet()).toURL().openStream()) {
            css = new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?s)/\\*.*?\\*/", "");
        }
        int endOfVariables = css.indexOf('}');
        Matcher variable = VARIABLE.matcher(css.substring(0, endOfVariables));
        while (variable.find()) {
            colours.put(variable.group(1), variable.group(2).strip());
        }
        rules = css.substring(endOfVariables);
    }

    @Test
    void theAgreedPalette() {
        assertEquals("#FF8A00", colours.get("-tm-accent"));
        assertEquals("#121212", colours.get("-tm-bg"));
        assertEquals("#191919", colours.get("-tm-sidebar"));
        assertEquals("#202020", colours.get("-tm-surface"));
        assertEquals("#292929", colours.get("-tm-input"));
        assertEquals("#F5F5F5", colours.get("-tm-text"));
        assertEquals("#A3A3A3", colours.get("-tm-muted"));
    }

    @Test
    void theRulesUseOnlyColoursFromTheFirstBlock() {
        List<String> direct = find("#[0-9A-Fa-f]{3,8}\\b|\\brgba?\\(|:[^;]*\\b(?:white|black|grey|gray)\\b", rules);
        assertEquals(List.of(), direct, "colours written directly into a rule");

        List<String> unknown = new ArrayList<>(find("-tm-[a-z-]+", rules));
        unknown.removeAll(colours.keySet());
        assertEquals(List.of(), unknown, "JavaFX ignores an unknown colour and only writes a warning");
    }

    private static List<String> find(String regex, String text) {
        return Pattern.compile(regex).matcher(text).results().map(r -> r.group().strip()).distinct().toList();
    }

    /** 4.5:1 is the WCAG 2 AA minimum for normal text. */
    @ParameterizedTest
    @CsvSource({
            "text, bg", "text, sidebar", "text, surface", "text, input", "text, hover", "text, accent-soft",
            "muted, bg", "muted, sidebar", "muted, surface", "muted, input", "muted, hover", "muted, table-header",
            "muted, accent-soft",
            "accent, bg", "accent, surface", "accent, accent-soft", "accent, table-header",
            "on-accent, accent", "on-accent, accent-hover",
            "success, surface", "success, success-soft", "warn, surface", "warn, warn-soft",
            "danger, surface", "danger, sidebar", "danger, hover", "danger, danger-soft",
            "on-danger, danger-fill", "on-danger, danger-fill-hover"})
    void textsAreEasyToRead(String text, String background) {
        assertContrast(4.5, text, background);
    }

    /** 3:1 is the WCAG 2 AA minimum for the outline of a field, which shows where to click. */
    @Test
    void fieldsStandOutFromTheirCard() {
        assertContrast(3, "field-border", "surface");
    }

    /** The row actions of a selected row are outlined with the colour of the fields. */
    @Test
    void rowActionsStandOutFromTheSelection() {
        assertContrast(3, "field-border", "accent-soft");
    }

    private void assertContrast(double minimum, String first, String second) {
        double a = luminance(colours.get("-tm-" + first));
        double b = luminance(colours.get("-tm-" + second));
        double contrast = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
        assertTrue(contrast >= minimum, first + " on " + second + ": " + contrast);
    }

    /** Relative luminance of "#RRGGBB" as defined by WCAG 2. */
    private static double luminance(String colour) {
        double[] weights = {0.2126, 0.7152, 0.0722};
        double sum = 0;
        for (int i = 0; i < 3; i++) {
            double part = Integer.parseInt(colour.substring(1 + 2 * i, 3 + 2 * i), 16) / 255.0;
            sum += weights[i] * (part <= 0.04045 ? part / 12.92 : Math.pow((part + 0.055) / 1.055, 2.4));
        }
        return sum;
    }
}
