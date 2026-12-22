package repository;

import database.DBConnection;
import model.ApiMovie;
import model.Movie;
import model.Review;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SqliteMovieRepository implements IMovieRepository {

    private static final Logger log = LoggerFactory.getLogger(SqliteMovieRepository.class);

    private final DBConnection dbConnection;
    private final Map<String, String> genreMapping;

    public SqliteMovieRepository(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
        this.genreMapping = initializeGenreMapping();
    }

    private Map<String, String> initializeGenreMapping() {
        return Map.ofEntries(
                Map.entry("Action", "Боевик"),
                Map.entry("Adventure", "Приключения"),
                Map.entry("Animation", "Анимация"),
                Map.entry("Biography", "Биография"),
                Map.entry("Comedy", "Комедия"),
                Map.entry("Crime", "Криминал"),
                Map.entry("Documentary", "Документальный"),
                Map.entry("Drama", "Драма"),
                Map.entry("Family", "Семейный"),
                Map.entry("Fantasy", "Фэнтези"),
                Map.entry("Film-Noir", "Нуар"),
                Map.entry("History", "Исторический"),
                Map.entry("Horror", "Ужасы"),
                Map.entry("Music", "Музыкальный"),
                Map.entry("Musical", "Мюзикл"),
                Map.entry("Mystery", "Детектив"),
                Map.entry("Romance", "Мелодрама"),
                Map.entry("Sci-Fi", "Фантастика"),
                Map.entry("Sport", "Спорт"),
                Map.entry("Thriller", "Триллер"),
                Map.entry("War", "Военный"),
                Map.entry("Western", "Вестерн")
        );
    }

    @Override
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

    @Override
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

    @Override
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

    @Override
    public AddMovieResult addMovie(long userId, int movieId) {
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
                return AddMovieResult.ADDED;
            }

            return AddMovieResult.ALREADY_EXISTS;

        } catch (SQLException e) {
            log.error("Ошибка при добавлении фильма в подборку", e);
            return AddMovieResult.ERROR;
        }
    }

    @Override
    public SaveMovieResult saveMovie(ApiMovie apiMovie) {
        if (apiMovie == null) {
            return SaveMovieResult.error();
        }

        if (apiMovie.getImdbId() == null || apiMovie.getImdbId().isBlank()) {
            log.warn("Невозможно сохранить фильм без IMDb ID.");
            return SaveMovieResult.error();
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
                    return SaveMovieResult.error();
                }

                saveMovieGenres(conn, movieId, apiMovie.getGenre());

                conn.commit();
                return SaveMovieResult.success(movieId);

            } catch (SQLException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }

        } catch (SQLException e) {
            log.error("Ошибка при сохранении фильма", e);
            return SaveMovieResult.error();
        }
    }

    @Override
    public boolean isPopularMoviesImportCompleted() {
        String sql = """
                SELECT setting_value
                FROM app_settings
                WHERE setting_key = 'popular_movies_loaded'
                """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            return rs.next() && "true".equals(rs.getString("setting_value"));

        } catch (SQLException e) {
            log.error("Ошибка при проверке статуса импорта", e);
            return false;
        }
    }

    @Override
    public boolean markPopularMoviesImportCompleted() {
        String sql = """
                INSERT OR REPLACE INTO app_settings (setting_key, setting_value)
                VALUES ('popular_movies_loaded', 'true')
                """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.executeUpdate();
            return true;

        } catch (SQLException e) {
            log.error("Ошибка при обновлении статуса импорта", e);
            return false;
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

    private void saveMovieGenres(Connection conn, int movieId, String apiGenres)
            throws SQLException {

        if (apiGenres == null || apiGenres.isBlank()) {
            return;
        }

        String[] genres = apiGenres.split("\\s*,\\s*");
        List<String> russianGenres = new ArrayList<>();

        for (String apiGenre : genres) {
            String russianGenre = genreMapping.get(apiGenre.trim());

            if (russianGenre != null && !russianGenres.contains(russianGenre)) {
                russianGenres.add(russianGenre);
            }
        }

        if (russianGenres.isEmpty()) {
            return;
        }

        String placeholders = String.join(
                ",",
                java.util.Collections.nCopies(russianGenres.size(), "?")
        );

        String selectSql = "SELECT id FROM genres WHERE name IN (" + placeholders + ")";

        List<Integer> genreIds = new ArrayList<>();

        try (PreparedStatement selectStmt = conn.prepareStatement(selectSql)) {
            for (int i = 0; i < russianGenres.size(); i++) {
                selectStmt.setString(i + 1, russianGenres.get(i));
            }

            try (ResultSet rs = selectStmt.executeQuery()) {
                while (rs.next()) {
                    genreIds.add(rs.getInt("id"));
                }
            }
        }

        String insertSql = """
                INSERT OR IGNORE INTO movie_genres (movie_id, genre_id)
                VALUES (?, ?)
                """;

        try (PreparedStatement insertStmt = conn.prepareStatement(insertSql)) {
            for (int genreId : genreIds) {
                insertStmt.setInt(1, movieId);
                insertStmt.setInt(2, genreId);
                insertStmt.addBatch();
            }

            insertStmt.executeBatch();
        }
    }

    @Override
    public boolean userHasMovie(long userId, int movieId) {
        String sql = """
                SELECT 1
                FROM user_movies
                WHERE tg_id = ? AND movie_id = ?
                LIMIT 1
                """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            stmt.setInt(2, movieId);

            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            log.error(
                    "Ошибка при проверке принадлежности фильма {} пользователю {}",
                    movieId,
                    userId,
                    e
            );
            return false;
        }
    }

    @Override
    public List<Movie> getUserMovies(long userId) {
        String sql = """
                SELECT m.id, m.title, m.description, m.imdb_rating
                FROM movies m
                JOIN user_movies um ON um.movie_id = m.id
                WHERE um.tg_id = ?
                ORDER BY m.title
                """;

        List<Movie> movies = new ArrayList<>();

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    movies.add(new Movie(
                            rs.getInt("id"),
                            rs.getString("title"),
                            "Неизвестно",
                            rs.getString("description"),
                            String.valueOf(rs.getDouble("imdb_rating"))
                    ));
                }
            }

        } catch (SQLException e) {
            log.error("Ошибка при получении личной подборки", e);
        }

        return movies;
    }

    @Override
    public Movie getRandomFromUser(long userId) {
        String sql = """
                SELECT m.id, m.title, m.description, m.imdb_rating
                FROM movies m
                JOIN user_movies um ON um.movie_id = m.id
                WHERE um.tg_id = ?
                ORDER BY RANDOM()
                LIMIT 1
                """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);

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
            log.error("Ошибка при выборе случайного фильма", e);
        }

        return null;
    }

    @Override
    public boolean deleteFromUserCollection(long userId, int movieId) {
        String sql = """
                DELETE FROM user_movies
                WHERE tg_id = ? AND movie_id = ?
                """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            stmt.setInt(2, movieId);

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            log.error("Ошибка при удалении фильма из подборки", e);
            return false;
        }
    }

    // -------------------- Отзывы --------------------

    @Override
    public List<Review> getUserReviews(long userId) {
        String sql = """
                SELECT r.id, m.title, r.rating, r.comment, r.rate_date
                FROM reviews r
                JOIN movies m ON m.id = r.movie_id
                WHERE r.tg_id = ?
                ORDER BY r.rate_date DESC
                """;

        List<Review> reviews = new ArrayList<>();

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    reviews.add(new Review(
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getInt("rating"),
                            rs.getString("comment"),
                            rs.getString("rate_date")
                    ));
                }
            }

            return reviews;

        } catch (SQLException e) {
            log.error("Ошибка при получении отзывов пользователя {}", userId, e);
            return null;
        }
    }

    @Override
    public List<Movie> getUserMoviesForReview(long userId) {
        String sql = """
                SELECT m.id, m.title, m.description, m.imdb_rating
                FROM movies m
                JOIN user_movies um ON um.movie_id = m.id
                WHERE um.tg_id = ?
                """;

        List<Movie> movies = new ArrayList<>();

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    movies.add(new Movie(
                            rs.getInt("id"),
                            rs.getString("title"),
                            "Неизвестно",
                            rs.getString("description"),
                            String.valueOf(rs.getDouble("imdb_rating"))
                    ));
                }
            }

        } catch (SQLException e) {
            log.error("Ошибка при получении фильмов для отзыва пользователя {}", userId, e);
        }

        return movies;
    }

    @Override
    public boolean userOwnsReview(long userId, int reviewId) {
        String sql = """
                SELECT 1
                FROM reviews
                WHERE tg_id = ? AND id = ?
                LIMIT 1
                """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            stmt.setInt(2, reviewId);

            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            log.error("Ошибка проверки отзыва {} пользователя {}", reviewId, userId, e);
            return false;
        }
    }

    @Override
    public int deleteReview(long userId, int reviewId) {
        String sql = """
                DELETE FROM reviews
                WHERE id = ? AND tg_id = ?
                """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, reviewId);
            stmt.setLong(2, userId);

            return stmt.executeUpdate();

        } catch (SQLException e) {
            log.error("Ошибка при удалении отзыва {} пользователя {}", reviewId, userId, e);
            return -1;
        }
    }

    @Override
    public boolean addReview(long userId, int movieId, int rating, String comment) {
        String sql = """
                INSERT INTO reviews (tg_id, movie_id, rating, comment, rate_date)
                VALUES (?, ?, ?, ?, datetime('now'))
                """;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            stmt.setInt(2, movieId);
            stmt.setInt(3, rating);
            stmt.setString(4, comment);

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            log.error("Ошибка при добавлении отзыва от пользователя {}", userId, e);
            return false;
        }
    }
}