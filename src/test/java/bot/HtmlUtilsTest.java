package bot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HtmlUtilsTest {

    @Test
    void escapeHtmlCharacters() {
        assertEquals(
                "&amp; &lt; &gt; &quot; &#39;",
                HtmlUtils.escape("& < > \" '")
        );
    }

    @Test
    void escapeNull() {
        assertEquals("", HtmlUtils.escape(null));
    }

    @Test
    void escapeEmptyString() {
        assertEquals("", HtmlUtils.escape(""));
    }

    @Test
    void escapeDoesNotDoubleEscapeAmpersands() {
        assertEquals("&amp;amp;", HtmlUtils.escape("&amp;"));
    }

    @Test
    void escapePlainText() {
        assertEquals("Matrix", HtmlUtils.escape("Matrix"));
    }
}