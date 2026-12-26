package kg.ecla.techmarket.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.text.Text;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.util.PseudoLanguage;

/**
 * Every word on every screen comes from the text files, so that a translation can reach it. The test language
 * puts these texts in «»; what remains outside may only be data of the shop, numbers and the name of the app.
 */
class ScreenTextsTest {

    @TempDir static Path tempDir;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @AfterEach
    void cleanup() throws Exception {
        FxTestSupport.waitForBackgroundWork();
        PseudoLanguage.backToEnglish();
        Session.clear();
    }

    @Test
    void everyWordOnEveryScreenAndDialogComesFromTheTextFiles() throws Exception {
        AllScreens screens = new AllScreens(tempDir);
        PseudoLanguage.use();
        Set<String> english = new TreeSet<>();
        int[] seen = {0};
        screens.visit(1000, 650, (name, root, title) -> {
            check(name, title, english);
            AllScreens.walk(root, node -> {
                seen[0]++;
                checkNode(name, node, english);
            });
        });
        assertEquals(Set.of(), english, "not from the text files");
        assertTrue(seen[0] > 3000, "the screens were filled: " + seen[0] + " nodes");
    }

    private static void checkNode(String screen, Node node, Set<String> english) {
        if (node instanceof Text text) {
            check(screen, text.getText(), english);
        }
        if (node instanceof Labeled labeled) {
            check(screen, labeled.getText(), english); // also the text of a button that shows only its icon
        }
        if (node instanceof TextField || node.getStyleClass().contains("text-area")) {
            check(screen, AllScreens.prompt(node), english);
        }
        if (node instanceof Control control && control.getTooltip() != null) {
            check(screen, control.getTooltip().getText(), english);
        }
        // Where Tooltip.install keeps the tooltip of a node that is no control, such as the bar of a chart.
        if (node.getProperties().get("javafx.scene.control.Tooltip") instanceof Tooltip tooltip) {
            check(screen, tooltip.getText(), english);
        }
    }

    private static void check(String screen, String shown, Set<String> english) {
        if (shown == null) {
            return;
        }
        String rest = shown;
        while (rest.matches("(?s).*«[^«»]*».*")) {
            rest = rest.replaceAll("«[^«»]*»", ""); // a text may contain another one, so from the inside out
        }
        rest = rest.replaceAll("«[^«»]*(…|\\.\\.\\.)$", ""); // a text that ends in dots because it is cut off
        for (String data : AllScreens.DATA) {
            rest = rest.replace(data, "");
        }
        rest = rest.replaceAll("\\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\\b", "") // formatted dates
                .replaceAll("^(TechMarket|T|A|KB)$", "");
        if (rest.matches("(?s).*\\p{L}.*")) {
            english.add(screen + ": " + shown);
        }
    }

    /** The check itself must find a text that is written in the code. */
    @Test
    void aWordThatIsNotFromTheTextFilesIsFound() {
        Set<String> english = new TreeSet<>();
        check("page", "«Order» «#5»: Completed", english);
        check("page", "Aigul Bekova", english);
        check("page", "Laptop Air 13 — $1,299.00 — «4 in stock»", english);
        check("page", "«Delete «Audio»?»", english);
        assertEquals(Set.of("page: «Order» «#5»: Completed"), english);
    }
}
