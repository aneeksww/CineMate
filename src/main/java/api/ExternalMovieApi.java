package api;

import java.net.http.HttpClient;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import model.ApiMovie;

public class ExternalMovieApi {

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final String apiKey;
    private final ObjectMapper mapper = new ObjectMapper();

    public ExternalMovieApi(String apiKey) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalStateException("OMDb API key not found!");
        }
        this.apiKey = apiKey;
    }

    public ApiMovie searchMovie(String title)
            throws java.io.IOException, InterruptedException {

        if (title == null || title.isBlank()) {
            return null;
        }

        String encodedTitle = URLEncoder.encode(title, StandardCharsets.UTF_8);

        String url = "https://www.omdbapi.com/?apikey="
                + apiKey + "&t=" + encodedTitle;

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
                    "OMDb API returned HTTP status: " + response.statusCode()
            );
        }

        JsonNode json = mapper.readTree(response.body());

        if (json == null || json.isEmpty()) {
            throw new IllegalStateException("OMDb API returned an empty response.");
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

        if (value == null || value.isNull() || value.asText().equals("N/A")) {
            return "";
        }

        return value.asText();
    }
}