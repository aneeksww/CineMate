package repository;

import database.DBConnection;
import model.Movie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class SqliteSharedCollectionRepository
        implements ISharedCollectionRepository {

    private static final Logger logger =
            LoggerFactory.getLogger(SqliteSharedCollectionRepository.class);

    private final DBConnection dbConnection;

    public SqliteSharedCollectionRepository(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    @Override
    public boolean saveShareToken(long ownerId, String token) {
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

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            logger.error(
                    "Ошибка при сохранении ссылки на коллекцию пользователя {}",
                    ownerId,
                    e
            );
            return false;
        }
    }

    @Override
    public boolean tokenExists(String token) {
        String sql = """
                SELECT 1
                FROM shared_collections
                WHERE token = ?
                """;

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

    @Override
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

    @Override
    public SharedCollectionImportStatus importSharedCollection(
            String token,
            long recipientId
    ) {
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
            connection.setAutoCommit(false);

            try {
                long ownerId;

                try (PreparedStatement checkStmt =
                             connection.prepareStatement(checkSql)) {

                    checkStmt.setString(1, token);

                    try (ResultSet rs = checkStmt.executeQuery()) {
                        if (!rs.next()) {
                            connection.rollback();
                            return SharedCollectionImportStatus.TOKEN_NOT_FOUND;
                        }

                        ownerId = rs.getLong("owner_tg_id");
                    }
                }

                if (ownerId == recipientId) {
                    connection.rollback();
                    return SharedCollectionImportStatus.OWN_COLLECTION;
                }

                int importedCount;

                try (PreparedStatement importStmt =
                             connection.prepareStatement(importSql)) {

                    importStmt.setLong(1, recipientId);
                    importStmt.setString(2, token);

                    importedCount = importStmt.executeUpdate();
                }

                connection.commit();

                if (importedCount == 0) {
                    return SharedCollectionImportStatus.NO_NEW_MOVIES;
                }

                return SharedCollectionImportStatus.SUCCESS;

            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }

        } catch (SQLException e) {
            logger.error("Ошибка при импорте расшаренной коллекции", e);
            return SharedCollectionImportStatus.ERROR;
        }
    }

    @Override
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
            logger.error(
                    "Ошибка при отзыве ссылки на коллекцию пользователя {}",
                    ownerId,
                    e
            );
            return false;
        }
    }
}