
package service;

import database.DBConnection;
import model.Movie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CollectionServiceTest {

    @TempDir
    Path tempDir;

    private CollectionService collectionService;
    private DBConnection dbConnection;

    @BeforeEach
    void setUp() throws Exception {
        String dbUrl = "jdbc:sqlite:"
                + tempDir.resolve("test.db").toAbsolutePath();

        dbConnection = new DBConnection() {
            @Override
            public Connection getConnection() throws SQLException {
                Connection connection = DriverManager.getConnection(dbUrl);

                try (Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA foreign_keys = ON");
                }

                return connection;
            }
        };

        initializeDatabase();
        collectionService = new CollectionService(dbConnection);
    }

    private void initializeDatabase() throws Exception {
        try (InputStream input = getClass()
                .getClassLoader()
                .getResourceAsStream("init.sql")) {

            assertNotNull(input, "Файл init.sql не найден");

            String sql;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(input, StandardCharsets.UTF_8))) {
                sql = reader.lines().collect(Collectors.joining("\n"));
            }

            try (Connection connection = dbConnection.getConnection();
                 Statement statement = connection.createStatement()) {

                for (String query : sql.split(";")) {
                    if (!query.isBlank()) {
                        statement.execute(query);
                    }
                }
            }
        }
    }

    private void insertUser(long userId) throws SQLException {
        String sql = "INSERT INTO users (tg_id, username) VALUES (?, ?)";

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.setString(2, "test_user");
            statement.executeUpdate();
        }
    }

    private int insertMovie(String title, String description, double rating)
            throws SQLException {

        String sql = """
                INSERT INTO movies (title, description, imdb_rating)
                VALUES (?, ?, ?)
                """;

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, title);
            statement.setString(2, description);
            statement.setDouble(3, rating);
            statement.executeUpdate();

            try (var keys = statement.getGeneratedKeys()) {
                assertTrue(keys.next(), "Не удалось получить ID фильма");
                return keys.getInt(1);
            }
        }
    }

    private void addMovieToCollection(long userId, int movieId)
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

    private void createUserWithMovie(long userId, String title,
                                     String description, double rating)
            throws SQLException {

        insertUser(userId);
        int movieId = insertMovie(title, description, rating);
        addMovieToCollection(userId, movieId);
    }

    private int getCollectionSize(long userId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM user_movies WHERE tg_id = ?";

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (var resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                return resultSet.getInt(1);
            }
        }
    }

    @Test
    void getUserMoviesReturnsMovies() throws SQLException {
        createUserWithMovie(123L, "Interstellar", "Space movie", 8.7);

        String result = collectionService.getUserMovies(123L);

        assertTrue(result.contains("Ваша подборка:"));
        assertTrue(result.contains("Interstellar"));
        assertTrue(result.contains("8.7"));
    }

    @Test
    void getUserMoviesReturnsMessageWhenCollectionIsEmpty()
            throws SQLException {

        insertUser(123L);

        String result = collectionService.getUserMovies(123L);

        assertEquals("В вашей подборке пока нет фильмов.", result);
    }

    @Test
    void getUserMoviesEscapesHtml() throws SQLException {
        createUserWithMovie(
                123L,
                "<script>Matrix</script>",
                "Description",
                8.0
        );

        String result = collectionService.getUserMovies(123L);

        assertTrue(result.contains(
                "&lt;script&gt;Matrix&lt;/script&gt;"
        ));
        assertFalse(result.contains("<script>"));
    }

    @Test
    void getUserMoviesEscapesAllHtmlSpecialCharacters()
            throws SQLException {

        createUserWithMovie(
                123L,
                "Tom & Jerry <Movie> \"Best\" 'Film'",
                "Description",
                8.0
        );

        String result = collectionService.getUserMovies(123L);

        assertTrue(result.contains(
                "Tom &amp; Jerry &lt;Movie&gt; "
                        + "&quot;Best&quot; &#39;Film&#39;"
        ));
        assertFalse(result.contains("Tom & Jerry <Movie>"));
    }

    @Test
    void getUserMoviesDoesNotReturnMoviesOfAnotherUser()
            throws SQLException {

        createUserWithMovie(123L, "Interstellar", "Space movie", 8.7);
        insertUser(456L);

        String result = collectionService.getUserMovies(456L);

        assertEquals("В вашей подборке пока нет фильмов.", result);
    }

    @Test
    void getRandomFromUserReturnsMovie() throws SQLException {
        createUserWithMovie(123L, "Interstellar", "Space movie", 8.7);

        String result = collectionService.getRandomFromUser(123L);

        assertTrue(result.contains("Interstellar"));
        assertTrue(result.contains("Space movie"));
        assertTrue(result.contains("8.7"));
    }

    @Test
    void getRandomFromUserReturnsMessageWhenCollectionIsEmpty()
            throws SQLException {

        insertUser(123L);

        String result = collectionService.getRandomFromUser(123L);

        assertEquals("В вашей подборке нет фильмов.", result);
    }

    @Test
    void getRandomFromUserEscapesHtml() throws SQLException {
        createUserWithMovie(
                123L,
                "<Matrix>",
                "<script>alert</script>",
                8.0
        );

        String result = collectionService.getRandomFromUser(123L);

        assertTrue(result.contains("&lt;Matrix&gt;"));
        assertTrue(result.contains(
                "&lt;script&gt;alert&lt;/script&gt;"
        ));
        assertFalse(result.contains("<script>"));
    }

    @Test
    void getRandomFromUserDoesNotReturnMoviesOfAnotherUser()
            throws SQLException {

        createUserWithMovie(123L, "Interstellar", "Space movie", 8.7);
        insertUser(456L);

        String result = collectionService.getRandomFromUser(456L);

        assertEquals("В вашей подборке нет фильмов.", result);
    }

    @Test
    void deleteFromUserCollectionDeletesMovie() throws SQLException {
        insertUser(123L);
        int movieId = insertMovie("Interstellar", "Space movie", 8.7);
        addMovieToCollection(123L, movieId);

        String result = collectionService.deleteFromUserCollection(
                123L, movieId
        );

        assertEquals("Фильм удален из подборки.", result);
        assertEquals(0, getCollectionSize(123L));
    }

    @Test
    void deleteFromUserCollectionReturnsMessageWhenMovieNotFound()
            throws SQLException {

        insertUser(123L);

        String result = collectionService.deleteFromUserCollection(
                123L, 999
        );

        assertEquals("Фильм не найден в подборке.", result);
    }

    @Test
    void deleteFromUserCollectionDoesNotDeleteAnotherUsersMovie()
            throws SQLException {

        createUserWithMovie(123L, "Interstellar", "Space movie", 8.7);
        insertUser(456L);

        String result = collectionService.deleteFromUserCollection(
                456L, 1
        );

        assertEquals("Фильм не найден в подборке.", result);
        assertEquals(1, getCollectionSize(123L));
    }

    @Test
    void getUserMoviesListReturnsMovies() throws SQLException {
        createUserWithMovie(123L, "Interstellar", "Space movie", 8.7);

        List<Movie> movies = collectionService.getUserMoviesList(123L);

        assertEquals(1, movies.size());
        assertEquals("Interstellar", movies.get(0).getTitle());
        assertEquals("8.7", movies.get(0).getRating());
    }

    @Test
    void getUserMoviesListReturnsEmptyListWhenCollectionIsEmpty()
            throws SQLException {

        insertUser(123L);

        List<Movie> movies = collectionService.getUserMoviesList(123L);

        assertNotNull(movies);
        assertTrue(movies.isEmpty());
    }

    @Test
    void getUserMoviesListDoesNotReturnAnotherUsersMovies()
            throws SQLException {

        createUserWithMovie(123L, "Interstellar", "Space movie", 8.7);
        insertUser(456L);

        List<Movie> movies = collectionService.getUserMoviesList(456L);

        assertNotNull(movies);
        assertTrue(movies.isEmpty());
    }

    @Test
    void getUserMoviesReturnsErrorWhenSqlFails() {
        DBConnection brokenConnection = new DBConnection() {
            @Override
            public Connection getConnection() throws SQLException {
                throw new SQLException("Database error");
            }
        };

        CollectionService service = new CollectionService(brokenConnection);

        String result = service.getUserMovies(123L);

        assertEquals("Подборка не найдена", result);
    }

    @Test
    void getRandomFromUserReturnsErrorWhenSqlFails() {
        DBConnection brokenConnection = new DBConnection() {
            @Override
            public Connection getConnection() throws SQLException {
                throw new SQLException("Database error");
            }
        };

        CollectionService service = new CollectionService(brokenConnection);

        String result = service.getRandomFromUser(123L);

        assertEquals("Случайный фильм не найден", result);
    }

    @Test
    void deleteFromUserCollectionReturnsErrorWhenSqlFails() {
        DBConnection brokenConnection = new DBConnection() {
            @Override
            public Connection getConnection() throws SQLException {
                throw new SQLException("Database error");
            }
        };

        CollectionService service = new CollectionService(brokenConnection);

        String result = service.deleteFromUserCollection(123L, 5);

        assertEquals("Фильм не удален", result);
    }

    @Test
    void getUserMoviesListReturnsEmptyListWhenSqlFails() {
        DBConnection brokenConnection = new DBConnection() {
            @Override
            public Connection getConnection() throws SQLException {
                throw new SQLException("Database error");
            }
        };

        CollectionService service = new CollectionService(brokenConnection);

        List<Movie> movies = service.getUserMoviesList(123L);

        assertNotNull(movies);
        assertTrue(movies.isEmpty());
    }
}
