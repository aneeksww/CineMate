
package service;

import database.DBConnection;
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
    private DBConnection mockDb;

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
        assertEquals(43, token.length());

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
    void testImportSharedCollection_WhenEmptyToken_ReturnsTokenNotFound() throws SQLException {
        SharedCollectionService service = createService();

        ImportResult result = service.importSharedCollectionResult(" ", 1L);

        assertEquals(ImportResult.TOKEN_NOT_FOUND, result);
        verifyNoInteractions(mockDb);
    }

    @Test
    void testImportSharedCollection_WhenTokenNotFound() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(false);

        ImportResult result = service.importSharedCollectionResult("bad", 1L);

        assertEquals(ImportResult.TOKEN_NOT_FOUND, result);
        verify(mockConnection).setAutoCommit(false);
        verify(mockConnection).rollback();
        verify(mockConnection, never()).commit();
    }

    @Test
    void testImportSharedCollection_WhenOwnCollection() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(true);
        when(mockResultSet.getLong("owner_tg_id")).thenReturn(1L);

        ImportResult result = service.importSharedCollectionResult("token", 1L);

        assertEquals(ImportResult.OWN_COLLECTION, result);
        verify(mockConnection).rollback();
        verify(mockConnection, never()).commit();
    }

    @Test
    void testImportSharedCollection_ReturnsSuccess() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(true);
        when(mockResultSet.getLong("owner_tg_id")).thenReturn(2L);
        when(mockStatement.executeUpdate()).thenReturn(3);

        ImportResult result = service.importSharedCollectionResult("token", 1L);

        assertEquals(ImportResult.SUCCESS, result);

        verify(mockConnection).setAutoCommit(false);
        verify(mockConnection).commit();
        verify(mockConnection, never()).rollback();

        verify(mockStatement).setLong(1, 1L);
        verify(mockStatement).setString(1, "token");
        verify(mockStatement).setLong(1, 1L);
        verify(mockStatement).setString(2, "token");
    }

    @Test
    void testImportSharedCollection_WhenNoNewMovies_ReturnsNoNewMovies() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(true);
        when(mockResultSet.getLong("owner_tg_id")).thenReturn(2L);
        when(mockStatement.executeUpdate()).thenReturn(0);

        ImportResult result = service.importSharedCollectionResult("token", 1L);

        assertEquals(ImportResult.NO_NEW_MOVIES, result);

        verify(mockConnection).commit();
        verify(mockConnection, never()).rollback();
    }

    @Test
    void testImportSharedCollection_WhenSqlError_ReturnsError() throws SQLException {
        SharedCollectionService service = createService();

        when(mockDb.getConnection()).thenReturn(mockConnection);
        when(mockConnection.prepareStatement(anyString())).thenReturn(mockStatement);
        when(mockStatement.executeQuery()).thenReturn(mockResultSet);
        when(mockResultSet.next()).thenReturn(true);
        when(mockResultSet.getLong("owner_tg_id")).thenReturn(2L);
        when(mockStatement.executeUpdate()).thenThrow(new SQLException("Import failed"));

        ImportResult result = service.importSharedCollectionResult("token", 1L);

        assertEquals(ImportResult.ERROR, result);

        verify(mockConnection).setAutoCommit(false);
        verify(mockConnection).rollback();
        verify(mockConnection, never()).commit();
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
