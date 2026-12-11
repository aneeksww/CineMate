package model;

public class ApiMovie {

    private final String imdbId;
    private final String title;
    private final String year;
    private final String genre;
    private final String description;
    private final String rating;

    public ApiMovie(String imdbId, String title, String year,
                    String genre, String description, String rating) {
        this.imdbId = imdbId;
        this.title = title;
        this.year = year;
        this.genre = genre;
        this.description = description;
        this.rating = rating;
    }

    public String getImdbId() {
        return imdbId;
    }

    public String getTitle() {
        return title;
    }

    public String getYear() {
        return year;
    }

    public String getGenre() {
        return genre;
    }

    public String getDescription() {
        return description;
    }

    public String getRating() {
        return rating;
    }
}