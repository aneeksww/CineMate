
package api;

import com.sun.net.httpserver.HttpServer;
import model.ApiMovie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ExternalMovieApiTest {

    private HttpServer server;
    private ExternalMovieApi api;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress("localhost", 0), 0
        );

        server.start();

        String url = "http://localhost:"
                + server.getAddress().getPort() + "/";

        api = new ExternalMovieApi(
                "test-key",
                HttpClient.newHttpClient(),
                url
        );
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void respond(int status, String body) {
        server.createContext("/", exchange -> {
            byte[] response = body.getBytes(StandardCharsets.UTF_8);

            exchange.sendResponseHeaders(status, response.length);

            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
    }

    @Test
    void searchMovieReturnsMovieWhenApiRespondsSuccessfully()
            throws Exception {

        respond(200, """
                {
                    "Response": "True",
                    "imdbID": "tt0816692",
                    "Title": "Interstellar",
                    "Year": "2014",
                    "Genre": "Adventure, Drama, Sci-Fi",
                    "Plot": "A team travels through a wormhole.",
                    "imdbRating": "8.7"
                }
                """);

        ApiMovie movie = api.searchMovie("Interstellar");

        assertNotNull(movie);
        assertEquals("tt0816692", movie.getImdbId());
        assertEquals("Interstellar", movie.getTitle());
        assertEquals("2014", movie.getYear());
        assertEquals("Adventure, Drama, Sci-Fi", movie.getGenre());
        assertEquals("8.7", movie.getRating());
    }

    @Test
    void searchMovieReturnsNullWhenMovieNotFound()
            throws Exception {

        respond(200, """
                {
                    "Response": "False",
                    "Error": "Movie not found!"
                }
                """);

        assertNull(api.searchMovie("Unknown Movie"));
    }

    @Test
    void searchMovieThrowsExceptionWhenResponseFieldIsMissing()
            throws Exception {

        respond(200, """
                {
                    "Title": "Interstellar",
                    "Year": "2014"
                }
                """);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> api.searchMovie("Interstellar")
        );

        assertTrue(exception.getMessage().contains("Response field"));
    }

    @Test
    void searchMovieThrowsExceptionWhenHttpStatusIsNot200() {
        respond(500, "Server error");

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> api.searchMovie("Interstellar")
        );

        assertTrue(exception.getMessage().contains("HTTP status: 500"));
    }

    @Test
    void searchMovieReturnsNullWhenTitleIsEmpty() throws Exception {
        assertNull(api.searchMovie(""));
        assertNull(api.searchMovie(null));
    }

    @Test
    void constructorThrowsExceptionWhenApiKeyIsMissing() {
        assertThrows(
                IllegalStateException.class,
                () -> new ExternalMovieApi(null)
        );

        assertThrows(
                IllegalStateException.class,
                () -> new ExternalMovieApi(" ")
        );
    }
}
