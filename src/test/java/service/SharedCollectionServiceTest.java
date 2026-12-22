package service;

import database.DBConnection;
import model.Movie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SharedCollectionServiceTest {

    @TempDir
    Path tempDir;

    private DBConnection testDb;
    private SharedCollectionService service;

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:sqlite:"
                + tempDir.resolve("test.db").toAbsolutePath();

        testDb = new DBConnection() {
            @Override
            public Connection getConnection() throws SQLException {
                Connection connection = DriverManager.getConnection(url);

                try (Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA foreign_keys = ON");
                }

                return connection;
            }
        };

        initializeDatabase();

        service = new SharedCollectionService(testDb);
    }

    private void initializeDatabase() throws Exception {
        try (InputStream input = getClass().getResourceAsStream("/init.sql")) {
            assertNotNull(input, "Файл init.sql не найден");

            String sql = new String(
                    input.readAllBytes(),
                    StandardCharsets.UTF_8
            );

            try (Connection connection = testDb.getConnection();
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

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.setString(2, "user" + userId);
            statement.executeUpdate();
        }
    }

    private void insertMovie(int movieId, String title) throws SQLException {
        String sql = """
                INSERT INTO movies (id, title, description, imdb_rating)
                VALUES (?, ?, ?, ?)
                """;

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, movieId);
            statement.setString(2, title);
            statement.setString(3, "Test description");
            statement.setDouble(4, 8.5);
            statement.executeUpdate();
        }
    }

    private void addMovieToCollection(long userId, int movieId)
            throws SQLException {

        String sql = """
                INSERT INTO user_movies (tg_id, movie_id)
                VALUES (?, ?)
                """;

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.setInt(2, movieId);
            statement.executeUpdate();
        }
    }

    private int getCollectionSize(long userId) throws SQLException {
        String sql = """
                SELECT COUNT(*)
                FROM user_movies
                WHERE tg_id = ?
                """;

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet rs = statement.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    @Test
    void createShareTokenReturnsValidToken() throws SQLException {
        insertUser(1L);

        String token = service.createShareToken(1L);

        assertNotNull(token);
        assertFalse(token.isBlank());
        assertEquals(43, token.length());
        assertTrue(service.tokenExists(token));
    }

    @Test
    void createShareTokenUpdatesExistingToken() throws SQLException {
        insertUser(1L);

        String firstToken = service.createShareToken(1L);
        String secondToken = service.createShareToken(1L);

        assertNotNull(firstToken);
        assertNotNull(secondToken);
        assertNotEquals(firstToken, secondToken);

        assertFalse(service.tokenExists(firstToken));
        assertTrue(service.tokenExists(secondToken));
    }

    @Test
    void tokenExistsReturnsFalseForUnknownToken() {
        assertFalse(service.tokenExists("unknown"));
    }

    @Test
    void tokenExistsReturnsFalseForNullOrBlankToken() {
        assertFalse(service.tokenExists(null));
        assertFalse(service.tokenExists(""));
        assertFalse(service.tokenExists("   "));
    }

    @Test
    void getSharedMoviesReturnsMoviesFromOwnerCollection()
            throws SQLException {

        insertUser(1L);
        insertMovie(10, "Matrix");
        addMovieToCollection(1L, 10);

        String token = service.createShareToken(1L);

        List<Movie> movies = service.getSharedMovies(token);

        assertNotNull(movies);
        assertEquals(1, movies.size());
        assertEquals("Matrix", movies.get(0).getTitle());
    }

    @Test
    void getSharedMoviesReturnsMoviesInAlphabeticalOrder()
            throws SQLException {

        insertUser(1L);
        insertMovie(10, "The Matrix");
        insertMovie(11, "Alien");
        insertMovie(12, "Interstellar");

        addMovieToCollection(1L, 10);
        addMovieToCollection(1L, 11);
        addMovieToCollection(1L, 12);

        String token = service.createShareToken(1L);

        List<Movie> movies = service.getSharedMovies(token);

        assertNotNull(movies);
        assertEquals(3, movies.size());
        assertEquals("Alien", movies.get(0).getTitle());
        assertEquals("Interstellar", movies.get(1).getTitle());
        assertEquals("The Matrix", movies.get(2).getTitle());
    }

    @Test
    void getSharedMoviesReturnsEmptyListForInvalidToken() {
        List<Movie> movies = service.getSharedMovies("unknown");

        assertNotNull(movies);
        assertTrue(movies.isEmpty());
    }

    @Test
    void getSharedMoviesReturnsEmptyListForBlankToken() {
        assertTrue(service.getSharedMovies(null).isEmpty());
        assertTrue(service.getSharedMovies("").isEmpty());
        assertTrue(service.getSharedMovies(" ").isEmpty());
    }

    @Test
    void importSharedCollectionReturnsTokenNotFound()
            throws SQLException {

        insertUser(1L);

        ImportResult result =
                service.importSharedCollectionResult("unknown", 1L);

        assertEquals(ImportResult.TOKEN_NOT_FOUND, result);
        assertEquals(0, getCollectionSize(1L));
    }

    @Test
    void importSharedCollectionReturnsTokenNotFoundForBlankToken()
            throws SQLException {

        insertUser(1L);

        assertEquals(
                ImportResult.TOKEN_NOT_FOUND,
                service.importSharedCollectionResult(" ", 1L)
        );

        assertEquals(0, getCollectionSize(1L));
    }

    @Test
    void importSharedCollectionRejectsOwnCollection()
            throws SQLException {

        insertUser(1L);
        insertMovie(10, "Matrix");
        addMovieToCollection(1L, 10);

        String token = service.createShareToken(1L);

        ImportResult result =
                service.importSharedCollectionResult(token, 1L);

        assertEquals(ImportResult.OWN_COLLECTION, result);
        assertEquals(1, getCollectionSize(1L));
    }

    @Test
    void importSharedCollectionImportsMovies()
            throws SQLException {

        insertUser(1L);
        insertUser(2L);

        insertMovie(10, "Matrix");
        insertMovie(11, "Interstellar");

        addMovieToCollection(1L, 10);
        addMovieToCollection(1L, 11);

        String token = service.createShareToken(1L);

        ImportResult result =
                service.importSharedCollectionResult(token, 2L);

        assertEquals(ImportResult.SUCCESS, result);
        assertEquals(2, getCollectionSize(2L));
    }

    @Test
    void importSharedCollectionReturnsNoNewMoviesWhenCollectionIsEmpty()
            throws SQLException {

        insertUser(1L);
        insertUser(2L);

        String token = service.createShareToken(1L);

        ImportResult result =
                service.importSharedCollectionResult(token, 2L);

        assertEquals(ImportResult.NO_NEW_MOVIES, result);
        assertEquals(0, getCollectionSize(2L));
    }

    @Test
    void importSharedCollectionDoesNotDuplicateExistingMovies()
            throws SQLException {

        insertUser(1L);
        insertUser(2L);

        insertMovie(10, "Matrix");
        insertMovie(11, "Interstellar");

        addMovieToCollection(1L, 10);
        addMovieToCollection(1L, 11);

        // Один фильм уже есть у получателя.
        addMovieToCollection(2L, 10);

        String token = service.createShareToken(1L);

        ImportResult result =
                service.importSharedCollectionResult(token, 2L);

        assertEquals(ImportResult.SUCCESS, result);
        assertEquals(2, getCollectionSize(2L));
    }

    @Test
    void importSharedCollectionReturnsNoNewMoviesWhenAllMoviesAlreadyExist()
            throws SQLException {

        insertUser(1L);
        insertUser(2L);

        insertMovie(10, "Matrix");

        addMovieToCollection(1L, 10);
        addMovieToCollection(2L, 10);

        String token = service.createShareToken(1L);

        ImportResult result =
                service.importSharedCollectionResult(token, 2L);

        assertEquals(ImportResult.NO_NEW_MOVIES, result);
        assertEquals(1, getCollectionSize(2L));
    }

    @Test
    void revokeShareReturnsTrueWhenShareExists()
            throws SQLException {

        insertUser(1L);

        String token = service.createShareToken(1L);

        assertTrue(service.revokeShare(1L));
        assertFalse(service.tokenExists(token));
    }

    @Test
    void revokeShareReturnsFalseWhenShareDoesNotExist()
            throws SQLException {

        insertUser(1L);

        assertFalse(service.revokeShare(1L));
    }
}
