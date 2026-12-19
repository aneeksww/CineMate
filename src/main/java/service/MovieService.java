package service;

import api.ExternalMovieApi;
import database.DBConnection;
import model.ApiMovie;
import model.Movie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MovieService {

    private static final Logger log = LoggerFactory.getLogger(MovieService.class);

    private final DBConnection dbConnection;
    private final ExternalMovieApi externalMovieApi;
    private final Map<String, String> genreMapping;

    public MovieService(DBConnection dbConnection, ExternalMovieApi externalMovieApi) {
        this.dbConnection = dbConnection;
        this.externalMovieApi = externalMovieApi;
        this.genreMapping = initializeGenreMapping();
    }

    public MovieService() {
        this(new DBConnection(), new ExternalMovieApi());
    }

    private Map<String, String> initializeGenreMapping() {
        return Map.ofEntries(
                Map.entry("Action", "Боевик"), Map.entry("Adventure", "Приключения"),
                Map.entry("Animation", "Анимация"), Map.entry("Biography", "Биография"),
                Map.entry("Comedy", "Комедия"), Map.entry("Crime", "Криминал"),
                Map.entry("Documentary", "Документальный"), Map.entry("Drama", "Драма"),
                Map.entry("Family", "Семейный"), Map.entry("Fantasy", "Фэнтези"),
                Map.entry("Film-Noir", "Нуар"), Map.entry("History", "Исторический"),
                Map.entry("Horror", "Ужасы"), Map.entry("Music", "Музыкальный"),
                Map.entry("Musical", "Мюзикл"), Map.entry("Mystery", "Детектив"),
                Map.entry("Romance", "Мелодрама"), Map.entry("Sci-Fi", "Фантастика"),
                Map.entry("Sport", "Спорт"), Map.entry("Thriller", "Триллер"),
                Map.entry("War", "Военный"), Map.entry("Western", "Вестерн")
        );
    }

    public String startAddMovie(long userId) {
        return "Введите название фильма:";
    }

    public String getBaseMovies() {
        String sql = "SELECT m.id, m.title, " +
                "(SELECT g.name FROM movie_genres mg " +
                " JOIN genres g ON g.id = mg.genre_id " +
                " WHERE mg.movie_id = m.id LIMIT 1) AS genre " +
                "FROM movies m " +
                "WHERE m.source = 'API'";
        List<Movie> movies = new ArrayList<>();

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                movies.add(new Movie(
                        rs.getInt("id"),
                        rs.getString("title"),
                        rs.getString("genre"),
                        ""
                ));
            }
        } catch (SQLException e) {
            log.error("Ошибка при получении базы фильмов", e);
            return "Ошибка при получении базы фильмов.";
        }

        if (movies.isEmpty()) {
            return "База фильмов пуста.";
        }

        StringBuilder sb = new StringBuilder("Культовая база:\n\n");
        for (Movie m : movies) {
            sb.append("• ").append(m.getTitle())
                    .append(" (").append(m.getGenre()).append(")\n");
        }
        return sb.toString();
    }

    public Map<Integer, String> getGenres() {
        String sql = """
        SELECT DISTINCT g.id, g.name
        FROM genres g
        JOIN movie_genres mg ON mg.genre_id = g.id
        JOIN movies m ON m.id = mg.movie_id
        WHERE m.source = 'API'
        ORDER BY g.name
        """;

        Map<Integer, String> genres = new LinkedHashMap<>();

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                genres.put(rs.getInt("id"), rs.getString("name"));
            }

        } catch (SQLException e) {
            log.error("Ошибка при получении жанров", e);
        }

        return genres;
    }

    public boolean isBaseEmpty() {
        String sql = "SELECT COUNT(*) FROM movies WHERE source = 'API'";

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            return rs.next() && rs.getInt(1) == 0;

        } catch (SQLException e) {
            log.error("Ошибка при проверке пустоты базы", e);
            return false;
        }
    }

    public boolean isPopularMoviesImportCompleted() {
        String sql = "SELECT setting_value FROM app_settings WHERE setting_key = 'popular_movies_loaded'";

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            return rs.next() && "true".equals(rs.getString("setting_value"));

        } catch (SQLException e) {
            log.error("Ошибка при проверке статуса импорта", e);
            return false;
        }
    }

    public void markPopularMoviesImportCompleted() {
        String sql = "INSERT OR REPLACE INTO app_settings (setting_key, setting_value) VALUES ('popular_movies_loaded', 'true')";

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.executeUpdate();
        } catch (SQLException e) {
            log.error("Ошибка при обновлении статуса импорта", e);
        }
    }

    public String getTopMoviesByGenre(int genreId) {
        List<Movie> movies = getTopMoviesByGenreList(genreId);

        if (movies.isEmpty()) {
            return "В этом жанре пока нет фильмов.";
        }

        StringBuilder sb = new StringBuilder("🏆 ТОП-10 ФИЛЬМОВ\n\n");
        int position = 1;
        for (Movie m : movies) {
            sb.append(position++).append(". ")
                    .append(m.getTitle()).append(" — ⭐ ")
                    .append(m.getRating()).append("\n");
        }
        return sb.toString();
    }

    public List<Movie> getTopMoviesByGenreList(int genreId) {
        String sql = """
        SELECT m.id, m.title, m.imdb_rating
        FROM movies m
        JOIN movie_genres mg ON mg.movie_id = m.id
        WHERE m.source = 'API'
          AND mg.genre_id = ?
          AND m.imdb_rating > 0
        ORDER BY m.imdb_rating DESC
        LIMIT 10
        """;

        List<Movie> movies = new ArrayList<>();

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, genreId);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    movies.add(new Movie(
                            rs.getInt("id"),
                            rs.getString("title"),
                            "Неизвестно",
                            "",
                            String.valueOf(rs.getDouble("imdb_rating"))
                    ));
                }
            }

        } catch (SQLException e) {
            log.error("Ошибка при получении топа фильмов", e);
        }

        return movies;
    }

    public String getRandomFromBase(int genreId) {
        Movie movie = getRandomFromBaseMovie(genreId);
        if (movie == null) {
            return "В этом жанре пока нет фильмов.";
        }
        return "🎬 <b>" + movie.getTitle() + "</b>\n\n"
                + movie.getDesc() + "\n\n"
                + "⭐ IMDb: " + movie.getRating();
    }

    public Movie getRandomFromBaseMovie(int genreId) {
        String sql = """
        SELECT m.id, m.title, m.description, m.imdb_rating
        FROM movies m
        JOIN movie_genres mg ON mg.movie_id = m.id
        WHERE m.source = 'API'
          AND mg.genre_id = ?
        ORDER BY RANDOM()
        LIMIT 1
        """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, genreId);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new Movie(
                            rs.getInt("id"),
                            rs.getString("title"),
                            "Неизвестно",
                            rs.getString("description"),
                            String.valueOf(rs.getDouble("imdb_rating"))
                    );
                }
            }

        } catch (SQLException e) {
            log.error("Ошибка при получении случайного фильма", e);
        }

        return null;
    }

    public String addMovie(long userId, int movieId) {
        String sql = """
        INSERT OR IGNORE INTO user_movies (tg_id, movie_id)
        VALUES (?, ?)
        """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            stmt.setInt(2, movieId);

            int rowsAffected = stmt.executeUpdate();

            if (rowsAffected == 1) {
                return "✅ Фильм добавлен в твою подборку!";
            } else {
                return "ℹ️ Этот фильм уже есть в твоей подборке.";
            }

        } catch (SQLException e) {
            log.error("Ошибка при добавлении фильма в подборку", e);
            return "Ошибка при добавлении фильма!";
        }
    }

    public ApiMovie findMovieByTitle(String title) {
        try {
            return externalMovieApi.searchMovie(title);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Поиск фильма был прерван: {}", title, e);
            return null;
        } catch (java.io.IOException | IllegalStateException e) {
            log.error("Ошибка при поиске фильма по названию: {}", title, e);
            return null;
        }
    }

    public int saveMovie(ApiMovie apiMovie) {
        if (apiMovie == null) {
            return -1;
        }
        if (apiMovie.getImdbId() == null || apiMovie.getImdbId().isBlank()) {
            log.warn("Невозможно сохранить фильм без IMDb ID.");
            return -1;
        }

        String sql = """
            INSERT OR IGNORE INTO movies
            (title, description, imdb_rating, source, external_id, api_provider)
            VALUES (?, ?, ?, 'API', ?, 'OMDB')
            """;

        String selectSql = """
            SELECT id FROM movies
            WHERE api_provider = 'OMDB' AND external_id = ?
            """;

        try (Connection conn = dbConnection.getConnection()) {
            conn.setAutoCommit(false);

            try {
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, apiMovie.getTitle());
                    stmt.setString(2, apiMovie.getDescription());
                    stmt.setDouble(3, parseRating(apiMovie.getRating()));
                    stmt.setString(4, apiMovie.getImdbId());
                    stmt.executeUpdate();
                }

                int movieId = -1;

                try (PreparedStatement selectStmt = conn.prepareStatement(selectSql)) {
                    selectStmt.setString(1, apiMovie.getImdbId());

                    try (ResultSet rs = selectStmt.executeQuery()) {
                        if (rs.next()) {
                            movieId = rs.getInt("id");
                        }
                    }
                }

                if (movieId == -1) {
                    conn.rollback();
                    return -1;
                }

                saveMovieGenres(conn, movieId, apiMovie.getGenre());
                conn.commit();
                return movieId;

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }

        } catch (SQLException e) {
            log.error("Ошибка при сохранении фильма", e);
            return -1;
        }
    }

    private double parseRating(String rating) {
        if (rating == null || rating.equals("N/A")) {
            return 0.0;
        }
        try {
            return Double.parseDouble(rating);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private void saveMovieGenres(Connection conn, int movieId, String apiGenres) throws SQLException {
        if (apiGenres == null || apiGenres.isBlank()) {
            return;
        }

        List<String> russianGenres = new ArrayList<>();

        for (String apiGenre : apiGenres.split(",")) {
            String russianGenre = genreMapping.get(apiGenre.trim());

            if (russianGenre != null && !russianGenres.contains(russianGenre)) {
                russianGenres.add(russianGenre);
            }
        }

        if (russianGenres.isEmpty()) {
            return;
        }

        String placeholders = String.join(",",
                java.util.Collections.nCopies(russianGenres.size(), "?"));

        String selectSql = "SELECT id, name FROM genres WHERE name IN (" + placeholders + ")";
        Map<String, Integer> genreIds = new LinkedHashMap<>();

        try (PreparedStatement selectStmt = conn.prepareStatement(selectSql)) {
            for (int i = 0; i < russianGenres.size(); i++) {
                selectStmt.setString(i + 1, russianGenres.get(i));
            }

            try (ResultSet rs = selectStmt.executeQuery()) {
                while (rs.next()) {
                    genreIds.put(rs.getString("name"), rs.getInt("id"));
                }
            }
        }

        String insertSql = "INSERT OR IGNORE INTO movie_genres (movie_id, genre_id) VALUES (?, ?)";

        try (PreparedStatement insertStmt = conn.prepareStatement(insertSql)) {
            for (String genre : russianGenres) {
                Integer genreId = genreIds.get(genre);

                if (genreId != null) {
                    insertStmt.setInt(1, movieId);
                    insertStmt.setInt(2, genreId);
                    insertStmt.addBatch();
                }
            }

            insertStmt.executeBatch();
        }
    }
}