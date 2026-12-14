package model;

public class Movie {
    private int id;
    private final String title;
    private final String genre;
    private final String description;
    private final String rating; // Добавили рейтинг

    // Конструктор с рейтингом (для подборки и базы)
    public Movie(int id, String title, String genre, String description, String rating) {
        this.id = id;
        this.title = title;
        this.genre = genre;
        this.description = description;
        this.rating = rating;
    }

    // Конструктор без рейтинга
    public Movie(int id, String title, String genre, String description) {
        this(id, title, genre, description, "0.0");
    }

    // Конструктор без id (если используется в API)
    public Movie(String title, String genre, String description) {
        this.title = title;
        this.genre = genre;
        this.description = description;
        this.rating = "0.0";
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getGenre() { return genre; }
    public String getDesc() { return description; }
    public String getRating() { return rating; }
}