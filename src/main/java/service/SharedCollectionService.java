package service;

import database.DB_connection;
import model.Movie;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SharedCollectionService {

    private static final Logger logger =
            LoggerFactory.getLogger(SharedCollectionService.class);

    private final DB_connection dbConnection;
    private final SecureRandom random = new SecureRandom();

    public SharedCollectionService(DB_connection dbConnection) {
        this.dbConnection = dbConnection;
    }

    // Создание или обновление ссылки на коллекцию
    public String createShareToken(long ownerId) {

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        String sql = """
                INSERT INTO shared_collections (owner_tg_id, token)
                VALUES (?, ?)
                ON CONFLICT(owner_tg_id)
                DO UPDATE SET
                    token = excluded.token,
                    created_at = CURRENT_TIMESTAMP
                """;

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, ownerId);
            stmt.setString(2, token);

            stmt.executeUpdate();

            return token;

        } catch (SQLException e) {
            logger.error("Ошибка при создании ссылки на коллекцию", e);
            return null;
        }
    }

    // Проверка существования токена
    public boolean tokenExists(String token) {
        String sql = "SELECT 1 FROM shared_collections WHERE token = ?";

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, token);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            logger.error("Ошибка при проверке токена", e);
            return false;
        }
    }

    // Получение фильмов владельца по токену
    public List<Movie> getSharedMovies(String token) {

        String sql = """
                SELECT m.id, m.title, m.description, m.imdb_rating
                FROM movies m
                JOIN user_movies um ON um.movie_id = m.id
                JOIN shared_collections sc ON sc.owner_tg_id = um.tg_id
                WHERE sc.token = ?
                ORDER BY m.title
                """;

        List<Movie> movies = new ArrayList<>();

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setString(1, token);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    movies.add(new Movie(
                            rs.getInt("id"),
                            rs.getString("title"),
                            "Неизвестно",
                            rs.getString("description"),
                            String.valueOf(rs.getDouble("imdb_rating"))
                    ));
                }
            }

            return movies;

        } catch (SQLException e) {
            logger.error("Ошибка при получении расшаренной коллекции", e);
            return null;
        }
    }

    // Импорт всей чужой коллекции (число вставленных строк; -1/-2 — ошибки)
    public int importSharedCollection(String token, long recipientId) {

        String checkSql = """
                SELECT owner_tg_id
                FROM shared_collections
                WHERE token = ?
                """;

        String importSql = """
                INSERT OR IGNORE INTO user_movies (tg_id, movie_id)
                SELECT ?, um.movie_id
                FROM user_movies um
                JOIN shared_collections sc
                    ON sc.owner_tg_id = um.tg_id
                WHERE sc.token = ?
                """;

        try (Connection connection = dbConnection.getConnection()) {

            try (PreparedStatement checkStmt = connection.prepareStatement(checkSql)) {
                checkStmt.setString(1, token);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (!rs.next()) {
                        return -1;
                    }
                    if (rs.getLong("owner_tg_id") == recipientId) {
                        return -2;
                    }
                }
            }

            try (PreparedStatement importStmt = connection.prepareStatement(importSql)) {
                importStmt.setLong(1, recipientId);
                importStmt.setString(2, token);
                return importStmt.executeUpdate();
            }

        } catch (SQLException e) {
            logger.error("Ошибка при импорте расшаренной коллекции", e);
            return -1;
        }
    }

    // Импорт всей чужой коллекции (enum-результат)
    public ImportResult importSharedCollectionResult(String token, long recipientId) {
        int result = importSharedCollection(token, recipientId);
        return switch (result) {
            case -2 -> ImportResult.OWN_COLLECTION;
            case -1 -> ImportResult.TOKEN_NOT_FOUND;
            default -> ImportResult.SUCCESS;
        };
    }

    // Отзыв ссылки владельцем
    public boolean revokeShare(long ownerId) {

        String sql = """
                DELETE FROM shared_collections
                WHERE owner_tg_id = ?
                """;

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, ownerId);

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            logger.error("Ошибка при отзыве ссылки на коллекцию", e);
            return false;
        }
    }
}