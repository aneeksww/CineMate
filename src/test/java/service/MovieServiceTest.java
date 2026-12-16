package service;

import api.ExternalMovieApi;
import database.DB_connection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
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

    @Test
    void testGetBaseMoviesReturnsString() throws SQLException {
        MovieService service = createService();

        // Настраиваем фейковую цепочку вызовов
        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        // Настраиваем фейковый ResultSet
        when(mockResultSet.next()).thenReturn(true, true, false);
        when(mockResultSet.getInt("id")).thenReturn(1, 2);
        when(mockResultSet.getString("title")).thenReturn("Матрица", "Начало");
        when(mockResultSet.getString("genre")).thenReturn("Фантастика", "Триллер");

        String result = service.getBaseMovies();

        assertNotNull(result);
        assertTrue(result.contains("Матрица"), "В списке должна быть 'Матрица'");
        assertTrue(result.contains("Начало"), "В списке должно быть 'Начало'");
        assertTrue(result.contains("Культовая база"), "Должен быть заголовок");

        verify(mockDbConnection, times(1)).getConnection();
    }

    @Test
    void testGetBaseMovies_WhenDbIsEmpty_ReturnsEmptyMessage() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        // Пустой ResultSet
        when(mockResultSet.next()).thenReturn(false);

        String result = service.getBaseMovies();

        assertEquals("База фильмов пуста.", result);
    }

    @Test
    void testGetBaseMovies_WhenSqlError_ReturnsErrorMessage() throws SQLException {
        MovieService service = createService();

        // Имитируем ошибку при подключении
        when(mockDbConnection.getConnection()).thenThrow(new SQLException("Database error"));

        String result = service.getBaseMovies();

        assertTrue(result.contains("Ошибка"), "Должно вернуться сообщение об ошибке");
    }

    @Test
    void testAddMovieReturnsSuccessMessage() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeUpdate()).thenReturn(1);

        String result = service.addMovie(1, "Тестовый фильм", 1);

        assertEquals("✅ Фильм добавлен в твою подборку!", result);
        verify(mockStatement).setLong(1, 1);
        verify(mockStatement).setInt(2, 1);
        verify(mockStatement).executeUpdate();
    }

    @Test
    void testGetGenresReturnsMap() throws SQLException {
        MovieService service = createService();

        when(mockDbConnection.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        when(mockResultSet.next()).thenReturn(true, false);
        when(mockResultSet.getInt("id")).thenReturn(1);
        when(mockResultSet.getString("name")).thenReturn("Боевик");

        var genres = service.getGenres();

        assertFalse(genres.isEmpty());
        assertEquals("Боевик", genres.get(1));
    }
}