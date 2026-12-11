package api;

import java.net.http.HttpClient;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import model.ApiMovie;

public class ExternalMovieApi {

    private final HttpClient client = HttpClient.newHttpClient();
    private final String apiKey = System.getenv("OMDB_API_KEY");
    private final ObjectMapper mapper = new ObjectMapper();

    public ExternalMovieApi() {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalStateException("OMDb API key not found!");
        }
    }

    public ApiMovie searchMovie(String title) throws Exception {

        String encodedTitle = URLEncoder.encode(title, StandardCharsets.UTF_8);

        String url = "https://www.omdbapi.com/?apikey="
                + apiKey + "&t=" + encodedTitle;

        URI uri = URI.create(url);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri)
                .GET()
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
        JsonNode json = mapper.readTree(response.body());
        if (json.get("Response").asText().equals("False")) {
            return null;
        }

        String imdbId = json.get("imdbID").asText();
        String titleFromApi = json.get("Title").asText();
        String year = json.get("Year").asText();
        String genre = json.get("Genre").asText();
        String description = json.get("Plot").asText();
        String rating = json.get("imdbRating").asText();

        return new ApiMovie(
                imdbId,
                titleFromApi,
                year,
                genre,
                description,
                rating
        );
    }
}