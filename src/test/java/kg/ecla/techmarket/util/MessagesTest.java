package kg.ecla.techmarket.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The lookup of texts, and the English text file itself: complete, without leftovers, correctly written. */
class MessagesTest {

    private static final Path MAIN = Path.of("src", "main");
    private static final Path ENGLISH = MAIN.resolve("resources/kg/ecla/techmarket/i18n/messages_en.properties");
    /** A text looked up by its complete key, or by the start of its key as in {@code get(messages + ".required")}. */
    private static final Pattern JAVA_TEXT = Pattern.compile("\"(?![a-z-]+\\.fxml\")([a-z][A-Za-z0-9]*(?:\\.[A-Za-z0-9]+)+)\"");
    private static final Pattern FXML_TEXT = Pattern.compile("\"%([^\"]+)\"");

    @AfterEach
    void english() {
        PseudoLanguage.backToEnglish();
    }

    @Test
    void aTextWithoutParametersIsShownAsItIsInTheFile() {
        assertEquals("Username must be 3-30 characters: letters, digits, '.', '_' or '-'",
                Messages.get("auth.usernameInvalid"));
    }

    @Test
    void parametersAreFilledInUnchanged() {
        assertEquals("Order #1234567 is already cancelled. Its products were returned to stock when it was cancelled.",
                Messages.get("order.alreadyCancelled", 1234567), "a number gets no thousands separators");
        assertEquals("\"Joe's {1} 'pro' {x}\" is out of stock. Remove it from the order.",
                Messages.get("order.item.outOfStock", "Joe's {1} 'pro' {x}"), "a name is never read as a pattern");
    }

    @Test
    void oneThingHasItsOwnForm() {
        assertEquals("\"Aigul\" cannot be deleted because this customer has 1 order. "
                + "Customers with orders are kept for the sales history.", Messages.count("customer.inUse", 1, "Aigul"));
        assertEquals("\"Aigul\" cannot be deleted because this customer has 21 orders. "
                + "Customers with orders are kept for the sales history.", Messages.count("customer.inUse", 21, "Aigul"));
    }

    @Test
    void anUnknownKeyIsAnError() {
        assertThrows(MissingResourceException.class, () -> Messages.get("no.such.key"));
    }

    @Test
    void theTextsFollowTheLanguageAndEnglishDoesNotDependOnWindows() {
        PseudoLanguage.use();
        assertEquals("«Save»", Messages.get("button.save"));
        assertEquals("«Save»", Messages.bundle().getString("button.save"), "FXML gets the same language");

        Locale windows = Locale.getDefault();
        try {
            Locale.setDefault(Locale.of("ru"));
            PseudoLanguage.backToEnglish();
            assertEquals("Save", Messages.get("button.save"));
            assertEquals("en", Messages.bundle().getLocale().getLanguage());
        } finally {
            Locale.setDefault(windows);
        }
    }

    @Test
    void everyKeyInTheCodeHasATextAndEveryTextIsUsed() throws IOException {
        Set<String> keys = Messages.bundle().keySet();
        Set<String> used = keysInTheCode(keys);

        Set<String> missing = new TreeSet<>();
        Set<String> unused = new TreeSet<>(keys);
        for (String key : used) {
            boolean complete = keys.contains(key);
            List<String> starting = keys.stream().filter(k -> k.startsWith(key + ".")).toList();
            if (!complete && starting.isEmpty()) {
                missing.add(key);
            }
            unused.remove(key);
            if (!complete) {
                starting.forEach(unused::remove);
            }
        }
        assertEquals(Set.of(), missing, "used in the code, but not in the file");
        assertEquals(Set.of(), unused, "in the file, but not used in the code");
    }

    /** Keys share their first word with some text of the file; this leaves out names of files and properties. */
    private static Set<String> keysInTheCode(Set<String> keys) throws IOException {
        Set<String> areas = new HashSet<>();
        keys.forEach(key -> areas.add(key.substring(0, key.indexOf('.'))));
        Set<String> used = new HashSet<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file : files.filter(f -> f.toString().matches(".*\\.(java|fxml)")).toList()) {
                boolean java = file.toString().endsWith(".java");
                Matcher text = (java ? JAVA_TEXT : FXML_TEXT).matcher(Files.readString(file));
                while (text.find()) {
                    String key = text.group(1);
                    if (!java || areas.contains(key.substring(0, key.indexOf('.')))) {
                        used.add(key);
                    }
                }
            }
        }
        assertTrue(used.size() > 100, "the search found the keys: " + used.size());
        return used;
    }

    @Test
    void theFileHasNoDuplicatesEmptyTextsOrWrongPatterns() throws IOException {
        Set<String> seen = new HashSet<>();
        List<String> problems = new ArrayList<>();
        for (String line : Files.readAllLines(ENGLISH)) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String key = line.substring(0, line.indexOf('='));
            String text = Messages.bundle().getString(key);
            if (!seen.add(key)) {
                problems.add(key + " is there twice; only the last text would be shown");
            }
            if (text.isBlank() || !text.equals(text.strip())) {
                problems.add(key + " is empty or has spaces around it");
            }
            if (text.contains("{") && text.replace("''", "").contains("'")) {
                problems.add(key + " has parameters and a single apostrophe, which would disappear");
            }
        }
        assertEquals(List.of(), problems);
        assertEquals(Messages.bundle().keySet(), seen);
    }

    @Test
    void everyCountedTextHasBothForms() {
        for (String key : Messages.bundle().keySet()) {
            if (key.endsWith(".one")) {
                assertTrue(Messages.bundle().containsKey(key.replaceFirst("one$", "other")), key);
            }
            if (key.endsWith(".other")) {
                assertTrue(Messages.bundle().containsKey(key.replaceFirst("other$", "one")), key);
            }
        }
        assertFalse(Messages.bundle().keySet().isEmpty());
    }
}
