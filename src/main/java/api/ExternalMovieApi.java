package api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import model.ApiMovie;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class ExternalMovieApi implements IMovieApi {

    private final HttpClient client;
    private final String apiKey;
    private final ObjectMapper mapper = new ObjectMapper();
    private final String apiUrl;

    public ExternalMovieApi(String apiKey) {
        this(
                apiKey,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .build(),
                "https://www.omdbapi.com/"
        );
    }

    // Конструктор для тестирования.
    public ExternalMovieApi(
            String apiKey,
            HttpClient client,
            String apiUrl
    ) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalStateException("OMDb API key not found!");
        }

        this.apiKey = apiKey;
        this.client = client;
        this.apiUrl = apiUrl;
    }

    @Override
    public ApiMovie searchMovie(String title)
            throws IOException, InterruptedException {

        if (title == null || title.isBlank()) {
            return null;
        }

        String encodedTitle = URLEncoder.encode(
                title,
                StandardCharsets.UTF_8
        );

        String separator = apiUrl.contains("?") ? "&" : "?";

        String url = apiUrl + separator
                + "apikey=" + apiKey
                + "&t=" + encodedTitle;

        URI uri = URI.create(url);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            throw new IllegalStateException(
                    "OMDb API returned HTTP status: "
                            + response.statusCode()
            );
        }

        JsonNode json = mapper.readTree(response.body());

        if (json == null || json.isEmpty()) {
            throw new IllegalStateException(
                    "OMDb API returned an empty response."
            );
        }

        JsonNode responseNode = json.get("Response");

        if (responseNode == null || responseNode.isNull()) {
            throw new IllegalStateException(
                    "OMDb API response does not contain the Response field."
            );
        }

        if ("False".equalsIgnoreCase(responseNode.asText())) {
            return null;
        }

        String imdbId = getField(json, "imdbID");
        String titleFromApi = getField(json, "Title");
        String year = getField(json, "Year");
        String genre = getField(json, "Genre");
        String description = getField(json, "Plot");
        String rating = getField(json, "imdbRating");

        if (imdbId.isBlank() || titleFromApi.isBlank()) {
            throw new IllegalStateException(
                    "OMDb API returned a movie without an IMDb ID or title."
            );
        }

        return new ApiMovie(
                imdbId,
                titleFromApi,
                year,
                genre,
                description,
                rating
        );
    }

    private String getField(JsonNode json, String field) {
        JsonNode value = json.get(field);

        if (value == null
                || value.isNull()
                || value.asText().equals("N/A")) {
            return "";
        }

        return value.asText();
    }
}