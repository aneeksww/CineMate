
package service;

import database.DBConnection;
import model.Movie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class CollectionServiceTest {

    private DBConnection dbConnection;
    private CollectionService collectionService;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet resultSet;

    @BeforeEach
    void setUp() throws SQLException {
        dbConnection = mock(DBConnection.class);
        collectionService = new CollectionService(dbConnection);

        connection = mock(Connection.class);
        statement = mock(PreparedStatement.class);
        resultSet = mock(ResultSet.class);

        when(dbConnection.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(resultSet);
    }

    @Test
    void getUserMoviesEscapesAllHtmlSpecialCharacters() throws SQLException {
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getInt("id")).thenReturn(1);
        when(resultSet.getString("title"))
                .thenReturn("Tom & Jerry <Movie> \"Best\" 'Film'");
        when(resultSet.getString("description")).thenReturn("Description");
        when(resultSet.getDouble("imdb_rating")).thenReturn(8.0);

        String result = collectionService.getUserMovies(123L);

        assertTrue(result.contains(
                "Tom &amp; Jerry &lt;Movie&gt; &quot;Best&quot; &#39;Film&#39;"
        ));
        assertFalse(result.contains("Tom & Jerry <Movie>"));
    }

    @Test
    void getRandomFromUserClosesJdbcResources() throws SQLException {
        when(resultSet.next()).thenReturn(false);

        collectionService.getRandomFromUser(123L);

        verify(resultSet).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void getUserMoviesClosesJdbcResources() throws SQLException {
        when(resultSet.next()).thenReturn(false);

        collectionService.getUserMovies(123L);

        verify(resultSet).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void getUserMoviesReturnsMovies() throws SQLException {
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getInt("id")).thenReturn(1);
        when(resultSet.getString("title")).thenReturn("Interstellar");
        when(resultSet.getString("description")).thenReturn("Space movie");
        when(resultSet.getDouble("imdb_rating")).thenReturn(8.7);

        String result = collectionService.getUserMovies(123L);

        assertTrue(result.contains("Ваша подборка:"));
        assertTrue(result.contains("Interstellar"));
        assertTrue(result.contains("8.7"));
        verify(statement).setLong(1, 123L);
    }

    @Test
    void getUserMoviesReturnsMessageWhenCollectionIsEmpty()
            throws SQLException {

        when(resultSet.next()).thenReturn(false);

        String result = collectionService.getUserMovies(123L);

        assertEquals("В вашей подборке пока нет фильмов.", result);
    }

    @Test
    void getUserMoviesEscapesHtml() throws SQLException {
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getInt("id")).thenReturn(1);
        when(resultSet.getString("title")).thenReturn("<script>Matrix</script>");
        when(resultSet.getString("description")).thenReturn("Description");
        when(resultSet.getDouble("imdb_rating")).thenReturn(8.0);

        String result = collectionService.getUserMovies(123L);

        assertTrue(result.contains("&lt;script&gt;Matrix&lt;/script&gt;"));
        assertFalse(result.contains("<script>"));
    }

    @Test
    void getUserMoviesReturnsErrorWhenSqlFails() throws SQLException {
        when(dbConnection.getConnection())
                .thenThrow(new SQLException("Database error"));

        String result = collectionService.getUserMovies(123L);

        assertEquals("Подборка не найдена", result);
    }

    @Test
    void getRandomFromUserReturnsMovie() throws SQLException {
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getString("title")).thenReturn("Interstellar");
        when(resultSet.getString("description")).thenReturn("Space movie");
        when(resultSet.getDouble("imdb_rating")).thenReturn(8.7);

        String result = collectionService.getRandomFromUser(123L);

        assertTrue(result.contains("Interstellar"));
        assertTrue(result.contains("Space movie"));
        assertTrue(result.contains("8.7"));
        verify(statement).setLong(1, 123L);
    }

    @Test
    void getRandomFromUserReturnsMessageWhenCollectionIsEmpty()
            throws SQLException {

        when(resultSet.next()).thenReturn(false);

        String result = collectionService.getRandomFromUser(123L);

        assertEquals("В вашей подборке нет фильмов.", result);
    }

    @Test
    void getRandomFromUserEscapesHtml() throws SQLException {
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getString("title")).thenReturn("<Matrix>");
        when(resultSet.getString("description")).thenReturn("<script>alert</script>");
        when(resultSet.getDouble("imdb_rating")).thenReturn(8.0);

        String result = collectionService.getRandomFromUser(123L);

        assertTrue(result.contains("&lt;Matrix&gt;"));
        assertTrue(result.contains("&lt;script&gt;alert&lt;/script&gt;"));
        assertFalse(result.contains("<script>"));
    }

    @Test
    void getRandomFromUserReturnsErrorWhenSqlFails()
            throws SQLException {

        when(dbConnection.getConnection())
                .thenThrow(new SQLException("Database error"));

        String result = collectionService.getRandomFromUser(123L);

        assertEquals("Случайный фильм не найден", result);
    }

    @Test
    void deleteFromUserCollectionDeletesMovie() throws SQLException {
        when(statement.executeUpdate()).thenReturn(1);

        String result = collectionService.deleteFromUserCollection(123L, 5);

        assertEquals("Фильм удален из подборки.", result);
        verify(statement).setLong(1, 123L);
        verify(statement).setInt(2, 5);
    }

    @Test
    void deleteFromUserCollectionReturnsMessageWhenMovieNotFound()
            throws SQLException {

        when(statement.executeUpdate()).thenReturn(0);

        String result = collectionService.deleteFromUserCollection(123L, 5);

        assertEquals("Фильм не найден в подборке.", result);
    }

    @Test
    void deleteFromUserCollectionReturnsErrorWhenSqlFails()
            throws SQLException {

        when(dbConnection.getConnection())
                .thenThrow(new SQLException("Database error"));

        String result = collectionService.deleteFromUserCollection(123L, 5);

        assertEquals("Фильм не удален", result);
    }

    @Test
    void getUserMoviesListReturnsMovies() throws SQLException {
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getInt("id")).thenReturn(1);
        when(resultSet.getString("title")).thenReturn("Interstellar");
        when(resultSet.getString("description")).thenReturn("Space movie");
        when(resultSet.getDouble("imdb_rating")).thenReturn(8.7);

        List<Movie> movies = collectionService.getUserMoviesList(123L);

        assertEquals(1, movies.size());
        assertEquals("Interstellar", movies.get(0).getTitle());
        assertEquals("8.7", movies.get(0).getRating());
    }

    @Test
    void getUserMoviesListReturnsEmptyListWhenCollectionIsEmpty()
            throws SQLException {

        when(resultSet.next()).thenReturn(false);

        List<Movie> movies = collectionService.getUserMoviesList(123L);

        assertNotNull(movies);
        assertTrue(movies.isEmpty());
    }

    @Test
    void getUserMoviesListReturnsEmptyListWhenSqlFails()
            throws SQLException {

        when(dbConnection.getConnection())
                .thenThrow(new SQLException("Database error"));

        List<Movie> movies = collectionService.getUserMoviesList(123L);

        assertNotNull(movies);
        assertTrue(movies.isEmpty());
    }
}
