package kg.ecla.techmarket.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.LongStream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The text file of each language: complete, really translated and correctly written. */
class TranslationsTest {

    private static final Path FOLDER = Path.of("src", "main", "resources", "kg", "ecla", "techmarket", "i18n");
    private static final ResourceBundle ENGLISH = Messages.texts(Language.EN);

    /** What is written with Latin letters in every language: names, abbreviations and examples. */
    private static final Pattern LATIN_NAMES = Pattern.compile("TechMarket|PBKDF2|MacBook Air|USD|USB|name@example\\.com|U(?= 盘)|\\*\\.db");

    /** Texts with nothing to translate, or whose word is the same in that language. */
    private static final Map<Language, Set<String>> SAME_AS_ENGLISH = Map.of(
            Language.DE, Set.of("button.ok", "format.kilobytes", "format.megabytes", "app.role", "column.minimum",
                    "column.status", "category.name", "customer.name", "order.details.name"),
            Language.ZH, Set.of("format.kilobytes", "format.megabytes"),
            Language.TR, Set.of("format.kilobytes", "format.megabytes", "column.minimum"));
    private static final Set<String> NO_WORDS = Set.of("count.productsAndUnits", "settings.restore.contents");

    /** Texts that tell the user what to click or where to go, with the text that is written there. */
    private static final Map<String, String> MENTIONED = Map.of(
            "product.stockChanged.quantityKept", "button.save",
            "product.stockChanged.quantityEntered", "button.save",
            "product.lowStockHint", "stock.low",
            "products.empty", "products.add",
            "categories.empty", "categories.add",
            "customers.empty", "customers.add",
            "orders.empty", "orders.add",
            "order.items.empty", "order.addItem",
            "order.new.noCustomers", "nav.customers",
            "order.new.noProducts", "nav.products");

    /** The letters of each alphabet; a wrong one is easily overlooked, such as the Kazakh қ in a Kyrgyz word. */
    private static final Map<Language, String> LETTERS = Map.of(
            Language.EN, "a-zA-Z",
            Language.RU, "а-яёА-ЯЁ",
            Language.KY, "а-яёА-ЯЁңөүҢӨҮ",
            Language.KK, "а-яёА-ЯЁәғқңөұүһіӘҒҚҢӨҰҮҺІ",
            Language.DE, "a-zA-ZäöüÄÖÜßØ",
            Language.TR, "a-zA-ZçğıöşüâÇĞİÖŞÜ",
            Language.ZH, "\\p{IsHan}");

    @ParameterizedTest
    @EnumSource
    void hasEveryTextInTheFormsOfTheLanguage(Language language) {
        Set<String> forms = new TreeSet<>(LongStream.rangeClosed(0, 200).mapToObj(language::pluralForm).toList());
        Set<String> expected = new TreeSet<>();
        for (String key : ENGLISH.keySet()) {
            if (key.endsWith(".one")) {
                forms.forEach(form -> expected.add(key.replaceFirst("one$", form)));
            } else if (!key.endsWith(".other")) {
                expected.add(key);
            }
        }
        assertEquals(expected, new TreeSet<>(Messages.texts(language).keySet()));
    }

    @ParameterizedTest
    @EnumSource
    void hasNoDuplicatesEmptyTextsOrWrongPatterns(Language language) throws IOException {
        ResourceBundle texts = Messages.texts(language);
        Set<String> seen = new HashSet<>();
        List<String> problems = new ArrayList<>();
        for (String line : Files.readAllLines(FOLDER.resolve("messages_" + language.tag() + ".properties"))) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String key = line.substring(0, line.indexOf('='));
            String text = texts.getString(key);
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
        assertEquals(texts.keySet(), seen);
    }

    /** A value that is missing in a translation, or a different limit, would mislead the user. */
    @ParameterizedTest
    @EnumSource
    void hasTheSameValuesNumbersAndLineBreaksAsEnglish(Language language) {
        ResourceBundle texts = Messages.texts(language);
        List<String> problems = new ArrayList<>();
        for (String key : texts.keySet()) {
            String english = ENGLISH.getString(englishKey(key));
            String text = texts.getString(key);
            for (String part : List.of("\\{\\d}", "\\d", "\n", "\\*")) {
                if (!all(part, text).equals(all(part, english))) {
                    problems.add(key + ": " + text);
                }
            }
        }
        assertEquals(List.of(), problems);
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = "EN")
    void isTranslated(Language language) {
        ResourceBundle texts = Messages.texts(language);
        Set<String> same = new TreeSet<>();
        for (String key : texts.keySet()) {
            if (texts.getString(key).equals(ENGLISH.getString(englishKey(key)))) {
                same.add(key);
            }
        }
        same.removeAll(NO_WORDS);
        assertEquals(new TreeSet<>(SAME_AS_ENGLISH.getOrDefault(language, Set.of())), same);
    }

    @ParameterizedTest
    @EnumSource
    void isWrittenInItsAlphabet(Language language) {
        ResourceBundle texts = Messages.texts(language);
        Pattern foreign = Pattern.compile("[\\p{L}&&[^" + LETTERS.get(language) + "]]+");
        Set<String> problems = new TreeSet<>();
        for (String key : texts.keySet()) {
            String text = LATIN_NAMES.matcher(texts.getString(key)).replaceAll("");
            foreign.matcher(text).results().forEach(word -> problems.add(key + ": " + word.group()));
        }
        // Chinese keeps the abbreviations of sizes and has one example of a name.
        if (language == Language.ZH) {
            problems.removeAll(Set.of("format.kilobytes: KB", "format.megabytes: MB",
                    "customer.name.prompt: Aigul", "customer.name.prompt: Bekova"));
        }
        assertEquals(Set.of(), problems);
    }

    @ParameterizedTest
    @EnumSource
    void namesButtonsAndPagesAsTheyAreShown(Language language) {
        ResourceBundle texts = Messages.texts(language);
        List<String> problems = new ArrayList<>();
        MENTIONED.forEach((key, button) -> {
            if (!texts.getString(key).contains(texts.getString(button))) {
                problems.add(key + " does not contain \"" + texts.getString(button) + "\"");
            }
        });
        assertEquals(List.of(), problems);
    }

    /** English has only two of the forms: "few" and "many" are its "other". */
    private static String englishKey(String key) {
        return key.replaceFirst("\\.(few|many)$", ".other");
    }

    private static List<String> all(String regex, String text) {
        return Pattern.compile(regex).matcher(text).results().map(r -> r.group()).sorted().toList();
    }
}
