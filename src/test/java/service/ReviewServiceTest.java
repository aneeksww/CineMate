
package service;

import database.DBConnection;
import model.Movie;
import model.Review;
import repository.SqliteMovieRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReviewServiceTest {

    @TempDir
    Path tempDir;

    private DBConnection dbConnection;
    private ReviewService reviewService;
    private String databaseUrl;

    @BeforeEach
    void setUp() throws SQLException {
        databaseUrl = "jdbc:sqlite:" +
                tempDir.resolve("test.db").toAbsolutePath();

        dbConnection = new DBConnection() {
            @Override
            public Connection getConnection() throws SQLException {
                return DriverManager.getConnection(databaseUrl);
            }
        };

        reviewService = new ReviewService(
                new SqliteMovieRepository(dbConnection)
        );

        try (Connection connection = dbConnection.getConnection();
             Statement statement = connection.createStatement()) {

            statement.execute("""
                    CREATE TABLE movies (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        title TEXT NOT NULL,
                        description TEXT,
                        imdb_rating REAL
                    )
                    """);

            statement.execute("""
                    CREATE TABLE user_movies (
                        tg_id INTEGER NOT NULL,
                        movie_id INTEGER NOT NULL,
                        PRIMARY KEY (tg_id, movie_id)
                    )
                    """);

            statement.execute("""
                    CREATE TABLE reviews (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        tg_id INTEGER NOT NULL,
                        movie_id INTEGER NOT NULL,
                        rating INTEGER NOT NULL,
                        comment TEXT,
                        rate_date TEXT
                    )
                    """);
        }
    }

    private void insertMovie(int movieId, String title,
                             String description, double rating)
            throws SQLException {

        String sql = """
                INSERT INTO movies (id, title, description, imdb_rating)
                VALUES (?, ?, ?, ?)
                """;

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, movieId);
            statement.setString(2, title);
            statement.setString(3, description);
            statement.setDouble(4, rating);
            statement.executeUpdate();
        }
    }

    private void insertUserMovie(long userId, int movieId)
            throws SQLException {

        String sql = """
                INSERT INTO user_movies (tg_id, movie_id)
                VALUES (?, ?)
                """;

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.setInt(2, movieId);
            statement.executeUpdate();
        }
    }

    private void insertReview(long userId, int movieId,
                              int rating, String comment)
            throws SQLException {

        String sql = """
                INSERT INTO reviews (tg_id, movie_id, rating, comment, rate_date)
                VALUES (?, ?, ?, ?, datetime('now'))
                """;

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.setInt(2, movieId);
            statement.setInt(3, rating);
            statement.setString(4, comment);
            statement.executeUpdate();
        }
    }

    private ReviewService createFailingService() {
        DBConnection failingConnection = new DBConnection() {
            @Override
            public Connection getConnection() throws SQLException {
                throw new SQLException("Test database error");
            }
        };

        return new ReviewService(
                new SqliteMovieRepository(failingConnection)
        );
    }

    @Test
    void testGetUserReviewsReturnsReviews() throws SQLException {
        insertMovie(1, "Interstellar", "Space", 8.7);
        insertReview(100L, 1, 10, "Отличный фильм!");

        String result = reviewService.getUserReviews(100L);

        assertTrue(result.contains("Ваши отзывы:"));
        assertTrue(result.contains("Interstellar"));
        assertTrue(result.contains("10"));
        assertTrue(result.contains("Отличный фильм!"));
    }

    @Test
    void testGetUserReviewsEscapesHtml() throws SQLException {
        insertMovie(1, "<Matrix> & \"Best\" 'Film'", "Movie", 8.7);
        insertReview(100L, 1, 9,
                "<script>alert('test')</script> & \"quote\"");

        String result = reviewService.getUserReviews(100L);

        assertTrue(result.contains("&lt;Matrix&gt;"));
        assertTrue(result.contains("&amp;"));
        assertTrue(result.contains("&quot;"));
        assertTrue(result.contains("&#39;"));
        assertTrue(result.contains("&lt;script&gt;"));
        assertFalse(result.contains("<script>"));
    }

    @Test
    void testGetUserReviewsWhenNoReviewsReturnsMessage() {
        String result = reviewService.getUserReviews(100L);

        assertEquals("У вас пока нет отзывов.", result);
    }

    @Test
    void testGetUserReviewsWhenDatabaseFailsReturnsError() {
        ReviewService service = createFailingService();

        String result = service.getUserReviews(100L);

        assertEquals("Ошибка при получении отзывов.", result);
    }

    @Test
    void testGetUserReviewsListReturnsReviews() throws SQLException {
        insertMovie(1, "Interstellar", "Space", 8.7);
        insertMovie(2, "Matrix", "Fantasy", 8.7);

        insertReview(100L, 1, 10, "Отлично!");
        insertReview(100L, 2, 9, "Хорошо!");
        insertReview(200L, 1, 5, "Другой пользователь");

        List<Review> reviews =
                reviewService.getUserReviewsList(100L);

        assertEquals(2, reviews.size());

        assertTrue(reviews.stream().anyMatch(
                review -> review.getMovieTitle().equals("Interstellar")
        ));

        assertTrue(reviews.stream().anyMatch(
                review -> review.getMovieTitle().equals("Matrix")
        ));

        assertTrue(reviews.stream().noneMatch(
                review -> review.getComment().equals("Другой пользователь")
        ));
    }

    @Test
    void testGetUserReviewsListWhenDatabaseFailsReturnsEmptyList() {
        ReviewService service = createFailingService();

        List<Review> reviews = service.getUserReviewsList(100L);

        assertNotNull(reviews);
        assertTrue(reviews.isEmpty());
    }

    @Test
    void testGetUserMoviesForReviewReturnsUserMovies()
            throws SQLException {

        insertMovie(1, "Interstellar", "Space", 8.7);
        insertMovie(2, "Matrix", "Fantasy", 8.7);
        insertMovie(3, "Inception", "Dream", 8.8);

        insertUserMovie(100L, 1);
        insertUserMovie(100L, 2);
        insertUserMovie(200L, 3);

        List<Movie> movies =
                reviewService.getUserMoviesForReview(100L);

        assertEquals(2, movies.size());

        assertTrue(movies.stream().anyMatch(
                movie -> movie.getTitle().equals("Interstellar")
        ));

        assertTrue(movies.stream().anyMatch(
                movie -> movie.getTitle().equals("Matrix")
        ));

        assertFalse(movies.stream().anyMatch(
                movie -> movie.getTitle().equals("Inception")
        ));
    }

    @Test
    void testGetUserMoviesForReviewWhenDatabaseFailsReturnsEmptyList() {
        ReviewService service = createFailingService();

        List<Movie> movies = service.getUserMoviesForReview(100L);

        assertNotNull(movies);
        assertTrue(movies.isEmpty());
    }

    @Test
    void testDeleteReviewSuccessfully() throws SQLException {
        insertMovie(1, "Интерстеллар", "Космос", 8.7);
        insertReview(100L, 1, 10, "Отлично!");

        int reviewId;

        try (Connection connection = dbConnection.getConnection();
             Statement statement = connection.createStatement();
             var resultSet = statement.executeQuery(
                     "SELECT id FROM reviews")) {

            assertTrue(resultSet.next());
            reviewId = resultSet.getInt("id");
        }

        String result = reviewService.deleteReview(100L, reviewId);

        assertEquals("🗑 Отзыв удалён.", result);
        assertTrue(reviewService.getUserReviewsList(100L).isEmpty());
    }

    @Test
    void testDeleteReviewWhenReviewDoesNotExist() {
        String result = reviewService.deleteReview(100L, 999);

        assertEquals("Отзыв не найден.", result);
    }

    @Test
    void testDeleteReviewDoesNotDeleteAnotherUsersReview()
            throws SQLException {

        insertMovie(1, "Interstellar", "Space", 8.7);
        insertReview(200L, 1, 10, "Отлично!");

        int reviewId;

        try (Connection connection = dbConnection.getConnection();
             Statement statement = connection.createStatement();
             var resultSet = statement.executeQuery(
                     "SELECT id FROM reviews")) {

            assertTrue(resultSet.next());
            reviewId = resultSet.getInt("id");
        }

        String result = reviewService.deleteReview(100L, reviewId);

        assertEquals("Отзыв не найден.", result);

        List<Review> otherUserReviews =
                reviewService.getUserReviewsList(200L);

        assertEquals(1, otherUserReviews.size());
    }

    @Test
    void testDeleteReviewWhenDatabaseFailsReturnsError() {
        ReviewService service = createFailingService();

        String result = service.deleteReview(100L, 1);

        assertEquals("Ошибка при удалении отзыва.", result);
    }

    @Test
    void testAddReviewSuccessfully() throws SQLException {
        insertMovie(1, "Interstellar", "Space", 8.7);

        String result =
                reviewService.addReview(100L, 1, 10, "Отличный фильм!");

        assertEquals("✅ Отзыв успешно добавлен!", result);

        List<Review> reviews =
                reviewService.getUserReviewsList(100L);

        assertEquals(1, reviews.size());
        assertEquals("Interstellar", reviews.get(0).getMovieTitle());
        assertEquals(10, reviews.get(0).getRating());
        assertEquals("Отличный фильм!", reviews.get(0).getComment());
    }

    @Test
    void testAddReviewWhenDatabaseFailsReturnsError() {
        ReviewService service = createFailingService();

        String result =
                service.addReview(100L, 1, 10, "Отличный фильм!");

        assertEquals("Ошибка при добавлении отзыва.", result);
    }
}
