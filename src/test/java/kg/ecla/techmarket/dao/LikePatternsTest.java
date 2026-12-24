package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LikePatternsTest {

    @Test
    void containsPatternIsTrimmedLowerCasedAndEscapesWildcards() {
        assertEquals("%%", LikePatterns.contains(null));
        assertEquals("%abc%", LikePatterns.contains(" ABC "));
        assertEquals("%ноутбуки%", LikePatterns.contains("НОУТБУКИ"));
        assertEquals("%50\\%\\_x\\\\%", LikePatterns.contains("50%_x\\"));
    }
}
