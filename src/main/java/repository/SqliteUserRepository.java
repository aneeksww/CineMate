package repository;

import database.DBConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class SqliteUserRepository implements IUserRepository {

    private static final Logger log =
            LoggerFactory.getLogger(SqliteUserRepository.class);

    private final DBConnection dbConnection;

    public SqliteUserRepository(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    @Override
    public boolean saveUser(long chatId, String username) {
        String sql = """
                INSERT INTO users (tg_id, username)
                VALUES (?, ?)
                ON CONFLICT(tg_id)
                DO UPDATE SET username = excluded.username
                """;

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, chatId);
            stmt.setString(2, username);

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            log.error("Ошибка при сохранении пользователя {}", chatId, e);
            return false;
        }
    }
}