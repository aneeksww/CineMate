
package repository;

import database.DBConnection;
import model.ApiMovie;
import model.Movie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SqliteMovieRepositoryTest {

    @TempDir
    Path tempDir;

    private SqliteMovieRepository repository;
    private DBConnection testDb;

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:sqlite:" +
                tempDir.resolve("test.db").toAbsolutePath();

        testDb = new DBConnection() {
            @Override
            public Connection getConnection() throws java.sql.SQLException {
                Connection connection = DriverManager.getConnection(url);

                try (Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA foreign_keys = ON");
                }

                return connection;
            }
        };

        testDb.initializeDatabase();
        repository = new SqliteMovieRepository(testDb);
    }

    @Test
    void saveMovie_shouldSaveMovieAndGenres() throws Exception {
        ApiMovie movie = new ApiMovie(
                "tt1234567",
                "Test Movie",
                "2020",
                "Drama, Sci-Fi",
                "Test description",
                "8.7"
        );

        SaveMovieResult result = repository.saveMovie(movie);

        assertTrue(result.isSuccess());
        assertTrue(result.getMovieId() > 0);

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT title, imdb_rating, source FROM movies WHERE id = ?"
             )) {

            statement.setInt(1, result.getMovieId());

            try (ResultSet rs = statement.executeQuery()) {
                assertTrue(rs.next());
                assertEquals("Test Movie", rs.getString("title"));
                assertEquals(8.7, rs.getDouble("imdb_rating"), 0.001);
                assertEquals("API", rs.getString("source"));
            }
        }

        assertEquals(2, countMovieGenres(result.getMovieId()));
    }

    @Test
    void saveMovie_shouldSaveGenresWithoutSpacesAfterComma() throws Exception {
        ApiMovie movie = new ApiMovie(
                "tt7654321",
                "No Spaces Movie",
                "2021",
                "Drama,Sci-Fi",
                "Test description",
                "8.1"
        );

        SaveMovieResult result = repository.saveMovie(movie);

        assertTrue(result.isSuccess());
        assertEquals(2, countMovieGenres(result.getMovieId()));
    }

    @Test
    void saveMovie_shouldIgnoreEmptyGenreValues() throws Exception {
        ApiMovie movie = new ApiMovie(
                "tt7654322",
                "Empty Genre Movie",
                "2021",
                "Drama,,Sci-Fi,",
                "Test description",
                "8.1"
        );

        SaveMovieResult result = repository.saveMovie(movie);

        assertTrue(result.isSuccess());
        assertEquals(2, countMovieGenres(result.getMovieId()));
    }

    @Test
    void saveMovie_shouldReturnErrorWhenMovieIsNull() {
        SaveMovieResult result = repository.saveMovie(null);

        assertFalse(result.isSuccess());
    }

    @Test
    void saveMovie_shouldReturnErrorWhenImdbIdIsMissing() {
        ApiMovie movie = new ApiMovie(
                null,
                "Test Movie",
                "2020",
                "Drama",
                "Description",
                "8.0"
        );

        SaveMovieResult result = repository.saveMovie(movie);

        assertFalse(result.isSuccess());
    }

    @Test
    void saveMovie_shouldNotCreateDuplicateMovie() throws Exception {
        ApiMovie movie = new ApiMovie(
                "tt1234567",
                "Test Movie",
                "2020",
                "Drama, Sci-Fi",
                "Test description",
                "8.7"
        );

        SaveMovieResult firstResult = repository.saveMovie(movie);
        SaveMovieResult secondResult = repository.saveMovie(movie);

        assertTrue(firstResult.isSuccess());
        assertTrue(secondResult.isSuccess());
        assertEquals(firstResult.getMovieId(), secondResult.getMovieId());

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM movies WHERE external_id = ?")) {

            statement.setString(1, "tt1234567");

            try (ResultSet rs = statement.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt(1));
            }
        }
    }

    @Test
    void addMovie_shouldReturnAddedAndAlreadyExists() throws Exception {
        long userId = 12345L;
        int movieId = insertMovie();

        insertUser(userId);

        assertEquals(
                AddMovieResult.ADDED,
                repository.addMovie(userId, movieId)
        );

        assertEquals(
                AddMovieResult.ALREADY_EXISTS,
                repository.addMovie(userId, movieId)
        );
    }

    @Test
    void getGenres_shouldReturnOnlyGenresUsedByApiMovies() throws Exception {
        int apiMovieId = insertApiMovie(
                "API Movie", 8.5, "Description"
        );
        int localMovieId = insertMovie();

        insertMovieGenre(apiMovieId, 3);
        insertMovieGenre(localMovieId, 4);

        Map<Integer, String> genres = repository.getGenres();

        assertEquals(1, genres.size());
        assertEquals("Драма", genres.get(3));
        assertFalse(genres.containsKey(4));
    }

    @Test
    void getTopMoviesByGenreList_shouldReturnTop10SortedByRating() throws Exception {
        for (int i = 1; i <= 12; i++) {
            int movieId = insertApiMovie(
                    "Movie " + i,
                    i,
                    "Description"
            );
            insertMovieGenre(movieId, 3);
        }

        List<Movie> movies = repository.getTopMoviesByGenreList(3);

        assertEquals(10, movies.size());
        assertEquals("Movie 12", movies.get(0).getTitle());
        assertEquals("Movie 3", movies.get(9).getTitle());
    }

    @Test
    void getRandomFromBaseMovie_shouldReturnMovieOfRequestedGenre() throws Exception {
        int movieId = insertApiMovie(
                "Random Movie",
                8.2,
                "Test description"
        );
        insertMovieGenre(movieId, 3);

        Movie movie = repository.getRandomFromBaseMovie(3);

        assertNotNull(movie);
        assertEquals("Random Movie", movie.getTitle());
    }

    @Test
    void getRandomFromBaseMovie_shouldReturnNullWhenGenreHasNoMovies() {
        Movie movie = repository.getRandomFromBaseMovie(999);

        assertNull(movie);
    }

    private int countMovieGenres(int movieId) throws Exception {
        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT COUNT(*)
                     FROM movie_genres
                     WHERE movie_id = ?
                     """)) {

            statement.setInt(1, movieId);

            try (ResultSet rs = statement.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    private int insertMovie() throws Exception {
        try (Connection connection = testDb.getConnection();
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("""
                    INSERT INTO movies (title, source)
                    VALUES ('Test Movie', 'LOCAL')
                    """);

            try (ResultSet rs = statement.executeQuery(
                    "SELECT last_insert_rowid()")) {

                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    private int insertApiMovie(String title, double rating, String description)
            throws Exception {

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO movies
                     (title, description, imdb_rating, source, external_id, api_provider)
                     VALUES (?, ?, ?, 'API', ?, 'OMDB')
                     """)) {

            statement.setString(1, title);
            statement.setString(2, description);
            statement.setDouble(3, rating);
            statement.setString(4, "test_" + title.replace(" ", "_"));
            statement.executeUpdate();

            try (ResultSet rs = connection.createStatement().executeQuery(
                    "SELECT last_insert_rowid()")) {

                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    private void insertMovieGenre(int movieId, int genreId) throws Exception {
        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO movie_genres (movie_id, genre_id)
                     VALUES (?, ?)
                     """)) {

            statement.setInt(1, movieId);
            statement.setInt(2, genreId);
            statement.executeUpdate();
        }
    }

    private void insertUser(long userId) throws Exception {
        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO users (tg_id, username) VALUES (?, ?)"
             )) {

            statement.setLong(1, userId);
            statement.setString(2, "test_user");
            statement.executeUpdate();
        }
    }
}
