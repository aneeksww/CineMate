
package util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HtmlUtilsTest {

    @Test
    void escapeShouldReplaceHtmlCharacters() {
        assertEquals(
                "&amp;&lt;&gt;&quot;&#39;",
                HtmlUtils.escape("&<>\"'")
        );
    }

    @Test
    void escapeShouldEscapeExistingEntityAmpersand() {
        assertEquals(
                "&amp;lt;",
                HtmlUtils.escape("&lt;")
        );
    }

    @Test
    void escapeShouldReturnEmptyStringForNull() {
        assertEquals("", HtmlUtils.escape(null));
    }

    @Test
    void escapeShouldPreserveOrdinaryText() {
        assertEquals(
                "The Matrix",
                HtmlUtils.escape("The Matrix")
        );
    }
}
