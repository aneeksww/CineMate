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

    private DBConnection testDb;
    private SqliteMovieRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        String dbUrl = "jdbc:sqlite:"
                + tempDir.resolve("test.db").toAbsolutePath();

        testDb = new DBConnection() {
            @Override
            public Connection getConnection() throws java.sql.SQLException {
                Connection connection = DriverManager.getConnection(dbUrl);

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
        ApiMovie apiMovie = new ApiMovie(
                "tt1234567",
                "Test Movie",
                "2020",
                "Drama, Sci-Fi",
                "Test description",
                "8.7"
        );

        SaveMovieResult result = repository.saveMovie(apiMovie);

        assertTrue(result.isSuccess());
        assertTrue(result.getMovieId() > 0);

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT title, imdb_rating, source FROM movies WHERE id = ?")) {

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
        ApiMovie apiMovie = new ApiMovie(
                "tt1234568",
                "No Spaces Movie",
                "2021",
                "Drama,Sci-Fi",
                "Description",
                "7.5"
        );

        SaveMovieResult result = repository.saveMovie(apiMovie);

        assertTrue(result.isSuccess());
        assertEquals(2, countMovieGenres(result.getMovieId()));
    }

    @Test
    void saveMovie_shouldIgnoreEmptyGenreValues() throws Exception {
        ApiMovie apiMovie = new ApiMovie(
                "tt1234569",
                "Empty Genres Movie",
                "2022",
                "Drama,,Sci-Fi,",
                "Description",
                "7.0"
        );

        SaveMovieResult result = repository.saveMovie(apiMovie);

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
        ApiMovie apiMovie = new ApiMovie(
                null,
                "Test Movie",
                "2020",
                "Drama",
                "Description",
                "8.0"
        );

        SaveMovieResult result = repository.saveMovie(apiMovie);

        assertFalse(result.isSuccess());
    }

    @Test
    void saveMovie_shouldReturnErrorWhenDatabaseFails() {
        DBConnection brokenDb = new DBConnection() {
            @Override
            public Connection getConnection() throws java.sql.SQLException {
                throw new java.sql.SQLException("Database connection failed");
            }
        };

        SqliteMovieRepository brokenRepository =
                new SqliteMovieRepository(brokenDb);

        ApiMovie apiMovie = new ApiMovie(
                "tt1234570",
                "Database Error Movie",
                "2020",
                "Drama",
                "Description",
                "8.0"
        );

        SaveMovieResult result = brokenRepository.saveMovie(apiMovie);

        assertFalse(result.isSuccess());
    }

    @Test
    void saveMovie_shouldSaveMovieWithInvalidRatingAsZero() throws Exception {
        ApiMovie apiMovie = new ApiMovie(
                "tt1234571",
                "Invalid Rating Movie",
                "2020",
                "Drama",
                "Description",
                "N/A"
        );

        SaveMovieResult result = repository.saveMovie(apiMovie);

        assertTrue(result.isSuccess());

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT imdb_rating FROM movies WHERE id = ?")) {

            statement.setInt(1, result.getMovieId());

            try (ResultSet rs = statement.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(0.0, rs.getDouble("imdb_rating"), 0.001);
            }
        }
    }

    @Test
    void saveMovie_shouldIgnoreUnknownGenres() throws Exception {
        ApiMovie apiMovie = new ApiMovie(
                "tt1234572",
                "Unknown Genre Movie",
                "2020",
                "Drama,UnknownGenre",
                "Description",
                "8.0"
        );

        SaveMovieResult result = repository.saveMovie(apiMovie);

        assertTrue(result.isSuccess());
        assertEquals(1, countMovieGenres(result.getMovieId()));
    }

    @Test
    void saveMovie_shouldNotCreateDuplicateMovies() throws Exception {
        ApiMovie apiMovie = new ApiMovie(
                "tt1234573",
                "Duplicate Movie",
                "2020",
                "Drama",
                "Description",
                "8.0"
        );

        SaveMovieResult firstResult = repository.saveMovie(apiMovie);
        SaveMovieResult secondResult = repository.saveMovie(apiMovie);

        assertTrue(firstResult.isSuccess());
        assertTrue(secondResult.isSuccess());
        assertEquals(firstResult.getMovieId(), secondResult.getMovieId());

        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM movies WHERE external_id = ?")) {

            statement.setString(1, "tt1234573");

            try (ResultSet rs = statement.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt(1));
            }
        }
    }

    @Test
    void addMovie_shouldAddMovieToUserCollection() throws Exception {
        int movieId = insertMovie("Local Movie");
        long userId = 123456L;

        insertUser(userId);

        AddMovieResult firstResult = repository.addMovie(userId, movieId);
        AddMovieResult secondResult = repository.addMovie(userId, movieId);

        assertEquals(AddMovieResult.ADDED, firstResult);
        assertEquals(AddMovieResult.ALREADY_EXISTS, secondResult);
    }

    @Test
    void getGenres_shouldReturnOnlyGenresOfApiMovies() throws Exception {
        int apiMovieId = insertApiMovie("API Movie", 8.0, "Description");
        int localMovieId = insertMovie("Local Movie");

        insertGenre(3, "Драма");
        insertGenre(4, "Комедия");

        insertMovieGenre(apiMovieId, 3);
        insertMovieGenre(localMovieId, 4);

        Map<Integer, String> genres = repository.getGenres();

        assertEquals(1, genres.size());
        assertEquals("Драма", genres.get(3));
        assertFalse(genres.containsKey(4));
    }

    @Test
    void getTopMoviesByGenreList_shouldReturnTop10MoviesSortedByRating()
            throws Exception {

        insertGenre(3, "Драма");

        for (int i = 1; i <= 12; i++) {
            int movieId = insertApiMovie(
                    "Movie " + i,
                    i,
                    "Description " + i
            );

            insertMovieGenre(movieId, 3);
        }

        List<Movie> movies = repository.getTopMoviesByGenreList(3);

        assertEquals(10, movies.size());
        assertEquals("Movie 12", movies.get(0).getTitle());
        assertEquals("Movie 3", movies.get(9).getTitle());
    }

    @Test
    void getRandomFromBaseMovie_shouldReturnMovieFromRequestedGenre()
            throws Exception {

        insertGenre(3, "Драма");

        int movieId = insertApiMovie(
                "Random Movie",
                8.5,
                "Random description"
        );

        insertMovieGenre(movieId, 3);

        Movie movie = repository.getRandomFromBaseMovie(3);

        assertNotNull(movie);
        assertEquals("Random Movie", movie.getTitle());
        assertEquals("Random description", movie.getDesc());
    }

    @Test
    void getRandomFromBaseMovie_shouldReturnNullWhenGenreHasNoMovies() {
        Movie movie = repository.getRandomFromBaseMovie(999);

        assertNull(movie);
    }

    @Test
    void getUserMovies_shouldReturnOnlyMoviesOfRequestedUserSortedByTitle()
            throws Exception {

        long firstUser = 111L;
        long secondUser = 222L;

        insertUser(firstUser);
        insertUser(secondUser);

        int movieZ = insertMovie("Z Movie");
        int movieA = insertMovie("A Movie");
        int movieB = insertMovie("B Movie");

        repository.addMovie(firstUser, movieZ);
        repository.addMovie(firstUser, movieA);
        repository.addMovie(secondUser, movieB);

        List<Movie> movies = repository.getUserMovies(firstUser);

        assertEquals(2, movies.size());
        assertEquals("A Movie", movies.get(0).getTitle());
        assertEquals("Z Movie", movies.get(1).getTitle());
    }

    @Test
    void getUserMovies_shouldReturnEmptyListWhenCollectionIsEmpty() {

        List<Movie> movies = repository.getUserMovies(111L);

        assertNotNull(movies);
        assertTrue(movies.isEmpty());
    }

    @Test
    void getRandomFromUser_shouldReturnMovieFromUsersCollection()
            throws Exception {

        long firstUser = 111L;
        long secondUser = 222L;

        insertUser(firstUser);
        insertUser(secondUser);

        int firstMovie = insertMovie("First Movie");
        int secondMovie = insertMovie("Second Movie");

        repository.addMovie(firstUser, firstMovie);
        repository.addMovie(secondUser, secondMovie);

        Movie movie = repository.getRandomFromUser(firstUser);

        assertNotNull(movie);
        assertEquals(firstMovie, movie.getId());
    }

    @Test
    void getRandomFromUser_shouldReturnNullWhenCollectionIsEmpty() {

        Movie movie = repository.getRandomFromUser(111L);

        assertNull(movie);
    }

    @Test
    void deleteFromUserCollection_shouldDeleteMovieOnlyForRequestedUser()
            throws Exception {

        long firstUser = 111L;
        long secondUser = 222L;

        insertUser(firstUser);
        insertUser(secondUser);

        int movieId = insertMovie("Shared Movie");

        repository.addMovie(firstUser, movieId);
        repository.addMovie(secondUser, movieId);

        boolean deleted = repository.deleteFromUserCollection(
                firstUser,
                movieId
        );

        assertTrue(deleted);
        assertTrue(repository.getUserMovies(firstUser).isEmpty());

        List<Movie> secondUserMovies = repository.getUserMovies(secondUser);

        assertEquals(1, secondUserMovies.size());
        assertEquals(movieId, secondUserMovies.get(0).getId());

        assertFalse(repository.deleteFromUserCollection(firstUser, movieId));
    }

    private int countMovieGenres(int movieId) throws Exception {
        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM movie_genres WHERE movie_id = ?")) {

            statement.setInt(1, movieId);

            try (ResultSet rs = statement.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    private int insertMovie(String title) throws Exception {
        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO movies (title, source) VALUES (?, 'LOCAL')")) {

            statement.setString(1, title);
            statement.executeUpdate();

            try (Statement idStatement = connection.createStatement();
                 ResultSet rs = idStatement.executeQuery(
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
            statement.setString(4, "test_" + title.replaceAll("\\s+", "_"));

            statement.executeUpdate();

            try (Statement idStatement = connection.createStatement();
                 ResultSet rs = idStatement.executeQuery(
                         "SELECT last_insert_rowid()")) {

                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    private void insertGenre(int id, String name) throws Exception {
        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT OR IGNORE INTO genres (id, name) VALUES (?, ?)")) {

            statement.setInt(1, id);
            statement.setString(2, name);
            statement.executeUpdate();
        }
    }

    private void insertMovieGenre(int movieId, int genreId) throws Exception {
        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO movie_genres (movie_id, genre_id) VALUES (?, ?)")) {

            statement.setInt(1, movieId);
            statement.setInt(2, genreId);
            statement.executeUpdate();
        }
    }

    private void insertUser(long userId) throws Exception {
        try (Connection connection = testDb.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT OR IGNORE INTO users (tg_id) VALUES (?)")) {

            statement.setLong(1, userId);
            statement.executeUpdate();
        }
    }
}