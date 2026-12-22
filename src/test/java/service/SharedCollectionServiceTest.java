package service;

import database.DB_connection;
import model.Movie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SharedCollectionServiceTest {

    @Mock
    private DB_connection mockDb;

    @Mock
    private Connection mockConnection;

    @Mock
    private PreparedStatement mockStatement;

    @Mock
    private ResultSet mockResultSet;

    private SharedCollectionService createService() {
        return new SharedCollectionService(mockDb);
    }

    @Test
    void testCreateShareTokenReturnsToken() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeUpdate()).thenReturn(1);

        String token = service.createShareToken(1L);

        assertNotNull(token);
        assertFalse(token.isBlank());
        verify(mockStatement).setLong(1, 1L);
        verify(mockStatement).setString(eq(2), anyString());
    }

    @Test
    void testGetSharedMoviesReturnsMovies() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);

        when(mockResultSet.next()).thenReturn(true, false);
        when(mockResultSet.getInt("id")).thenReturn(10);
        when(mockResultSet.getString("title")).thenReturn("Matrix");
        when(mockResultSet.getString("description")).thenReturn("Neo");
        when(mockResultSet.getDouble("imdb_rating")).thenReturn(8.7);

        List<Movie> movies = service.getSharedMovies("token");

        assertNotNull(movies);
        assertEquals(1, movies.size());
        assertEquals("Matrix", movies.get(0).getTitle());
        verify(mockStatement).setString(1, "token");
    }

    @Test
    void testGetSharedMovies_WhenSqlError_ReturnsNull() throws SQLException {
        SharedCollectionService service = createService();
        when(mockDb.getConnection()).thenThrow(new SQLException("boom"));

        List<Movie> movies = service.getSharedMovies("token");

        assertNull(movies);
    }

    @Test
    void testImportSharedCollection_WhenTokenNotFound_ReturnsMinusOne() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(false);

        int result = service.importSharedCollection("bad", 1L);

        assertEquals(-1, result);
    }

    @Test
    void testImportSharedCollection_WhenOwnCollection_ReturnsMinusTwo() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(true);
        when(mockResultSet.getLong("owner_tg_id")).thenReturn(1L);

        int result = service.importSharedCollection("token", 1L);

        assertEquals(-2, result);
    }

    @Test
    void testImportSharedCollection_ReturnsImportedCount() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(true);
        when(mockResultSet.getLong("owner_tg_id")).thenReturn(2L);
        when(mockStatement.executeUpdate()).thenReturn(3);

        int result = service.importSharedCollection("token", 1L);

        assertEquals(3, result);
    }

    @Test
    void testRevokeShareReturnsTrueWhenDeleted() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeUpdate()).thenReturn(1);

        assertTrue(service.revokeShare(1L));
    }

    @Test
    void testRevokeShareReturnsFalseWhenNothingDeleted() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeUpdate()).thenReturn(0);

        assertFalse(service.revokeShare(1L));
    }

}