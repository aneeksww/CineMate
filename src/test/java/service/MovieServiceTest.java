package service;

import api.ExternalMovieApi;
import database.DB_connection;
import model.ApiMovie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MovieServiceTest {

    @Mock
    private DB_connection mockDbConnection;

    @Mock
    private ExternalMovieApi mockExternalApi;

    @Mock
    private Connection mockConnection;

    @Mock
    private PreparedStatement mockStatement;

    @Mock
    private ResultSet mockResultSet;

    private MovieService createService() {
        return new MovieService(mockDbConnection, mockExternalApi);
    }

    // ---------- getBaseMovies ----------

    @Test
    void testGetBaseMoviesReturnsFormattedList() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        when(mockResultSet.next()).thenReturn(true, true, false);
        when(mockResultSet.getInt("id")).thenReturn(1, 2);
        when(mockResultSet.getString("title")).thenReturn("Матрица", "Начало");
        when(mockResultSet.getString("genre")).thenReturn("Фантастика", "Триллер");

        String result = service.getBaseMovies();

        assertNotNull(result);
        assertTrue(result.startsWith("Культовая база:"));
        assertTrue(result.contains("• Матрица (Фантастика)"));
        assertTrue(result.contains("• Начало (Триллер)"));
        verify(mockDbConnection, times(1)).getConnection();
    }

    @Test
    void testGetBaseMovies_WhenDbIsEmpty_ReturnsEmptyMessage() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(false);

        String result = service.getBaseMovies();

        assertEquals("База фильмов пуста.", result);
    }

    @Test
    void testGetBaseMovies_WhenSqlError_ReturnsErrorMessage() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenThrow(new SQLException("Database error"));

        String result = service.getBaseMovies();

        assertEquals("Ошибка при получении базы фильмов.", result);
    }

    // ---------- getGenres ----------

    @Test
    void testGetGenresReturnsOrderedMap() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        when(mockResultSet.next()).thenReturn(true, true, false);
        when(mockResultSet.getInt("id")).thenReturn(1, 2);
        when(mockResultSet.getString("name")).thenReturn("Боевик", "Комедия");

        Map<Integer, String> genres = service.getGenres();

        assertEquals(2, genres.size());
        assertEquals("Боевик", genres.get(1));
        assertEquals("Комедия", genres.get(2));
    }

    @Test
    void testGetGenres_WhenSqlError_ReturnsEmptyMap() throws SQLException {
        MovieService service = createService();
        when(mockDbConnection.getConnection()).thenThrow(new SQLException("boom"));

        Map<Integer, String> genres = service.getGenres();

        assertTrue(genres.isEmpty());
    }

    // ---------- addMovie ----------

    @Test
    void testAddMovie_ReturnsSuccessAndPassesParameters() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeUpdate()).thenReturn(1);

        String result = service.addMovie(42L, "Тестовый фильм", 7);

        assertEquals("✅ Фильм добавлен в твою подборку!", result);
        verify(mockStatement).setLong(1, 42L);
        verify(mockStatement).setInt(2, 7);
        verify(mockStatement).executeUpdate();
    }

    @Test
    void testAddMovie_WhenSqlError_ReturnsErrorMessage() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenThrow(new SQLException("boom"));

        String result = service.addMovie(1L, "X", 1);

        assertEquals("Ошибка при добавлении фильма!", result);
    }

    // ---------- getTopMoviesByGenre ----------

    @Test
    void testGetTopMoviesByGenre_ReturnsNumberedList() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        when(mockResultSet.next()).thenReturn(true, true, false);
        when(mockResultSet.getString("title")).thenReturn("Матрица", "Начало");
        when(mockResultSet.getDouble("imdb_rating")).thenReturn(8.7, 8.8);

        String result = service.getTopMoviesByGenre(4);

        assertTrue(result.contains("1. Матрица — ⭐ 8.7"));
        assertTrue(result.contains("2. Начало — ⭐ 8.8"));
        verify(mockStatement).setInt(1, 4);
    }

    @Test
    void testGetTopMoviesByGenre_WhenEmpty_ReturnsEmptyMessage() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(false);

        String result = service.getTopMoviesByGenre(99);

        assertEquals("В этом жанре пока нет фильмов.", result);
    }

    // ---------- getRandomFromBase ----------

    @Test
    void testGetRandomFromBase_ReturnsMovieDescription() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        when(mockResultSet.next()).thenReturn(true);
        when(mockResultSet.getString("title")).thenReturn("Интерстеллар");
        when(mockResultSet.getString("description")).thenReturn("Космос и любовь");
        when(mockResultSet.getDouble("imdb_rating")).thenReturn(8.7);

        String result = service.getRandomFromBase(4);

        assertTrue(result.contains("Интерстеллар"));
        assertTrue(result.contains("Космос и любовь"));
        assertTrue(result.contains("⭐ IMDb: 8.7"));
    }

    @Test
    void testGetRandomFromBase_WhenEmpty_ReturnsEmptyMessage() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(false);

        String result = service.getRandomFromBase(4);

        assertEquals("В этом жанре пока нет фильмов.", result);
    }

    // ---------- findMovieByTitle ----------

    @Test
    void testFindMovieByTitle_DelegatesToApi() throws Exception {
        MovieService service = createService();
        ApiMovie expected = new ApiMovie("tt0133093", "The Matrix", "1999",
                "Action, Sci-Fi", "Neo", "8.7");
        when(mockExternalApi.searchMovie("Matrix")).thenReturn(expected);

        ApiMovie actual = service.findMovieByTitle("Matrix");

        assertSame(expected, actual);
        verify(mockExternalApi).searchMovie("Matrix");
    }

    @Test
    void testFindMovieByTitle_WhenApiThrows_ReturnsNull() throws Exception {
        MovieService service = createService();
        when(mockExternalApi.searchMovie("Matrix")).thenThrow(new Exception("network"));

        ApiMovie actual = service.findMovieByTitle("Matrix");

        assertNull(actual);
    }

    // ---------- saveMovie + parseRating ----------

    @Test
    void testSaveMovie_SavesMovieAndGenresAndParsesRating() throws SQLException {
        MovieService service = createService();

        ApiMovie apiMovie = new ApiMovie(
                "tt0133093",
                "The Matrix",
                "1999",
                "Action, Sci-Fi",
                "Neo learns the truth",
                "8.7"
        );

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeUpdate()).thenReturn(1);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        // Первый next() — SELECT id FROM movies (movieId = 10)
        // Далее для каждого жанра (Action, Sci-Fi) — SELECT id FROM genres (genreId = 1 / 4)
        when(mockResultSet.next()).thenReturn(true, true, true);
        when(mockResultSet.getInt("id")).thenReturn(10, 1, 4);

        int movieId = service.saveMovie(apiMovie);

        assertEquals(10, movieId);

        // Проверяем, что INSERT фильма получил корректный рейтинг 8.7
        verify(mockStatement).setDouble(3, 8.7);
        verify(mockStatement).setString(1, "The Matrix");
        verify(mockStatement).setString(2, "Neo learns the truth");
        verify(mockStatement).setString(4, "tt0133093");

        // Коммит был
        verify(mockConnection).commit();
        verify(mockConnection, never()).rollback();
    }

    @Test
    void testSaveMovie_WithNaRating_TreatsAsZero() throws SQLException {
        MovieService service = createService();

        ApiMovie apiMovie = new ApiMovie("tt0001", "No Rating", "2000",
                "Drama", "desc", "N/A");

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeUpdate()).thenReturn(1);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        when(mockResultSet.next()).thenReturn(true, true); // movie id + 1 genre
        when(mockResultSet.getInt("id")).thenReturn(5, 3);

        int movieId = service.saveMovie(apiMovie);

        assertEquals(5, movieId);
        verify(mockStatement).setDouble(3, 0.0);
    }

    @Test
    void testSaveMovie_WithNullMovie_ReturnsMinusOne() {
        MovieService service = createService();

        int movieId = service.saveMovie(null);

        assertEquals(-1, movieId);
    }

    @Test
    void testSaveMovie_WhenMovieNotSelected_RollsBackAndReturnsMinusOne() throws SQLException {
        MovieService service = createService();

        ApiMovie apiMovie = new ApiMovie("tt9999", "Broken", "2020",
                "Drama", "desc", "7.0");

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeUpdate()).thenReturn(1);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(false); // SELECT id вернул пусто

        int movieId = service.saveMovie(apiMovie);

        assertEquals(-1, movieId);
        verify(mockConnection).rollback();
        verify(mockConnection, never()).commit();
    }
}