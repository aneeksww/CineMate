package data;

import database.DBConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class UserData {

    private static final Logger log = LoggerFactory.getLogger(UserData.class);
    private final DBConnection dbConnection;

    public UserData(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    public void saveUser(long chatId, String username) {
        String sql = "INSERT INTO users (tg_id, username)\n" +
                "VALUES (?, ?)\n" +
                "ON CONFLICT(tg_id) DO UPDATE SET username = excluded.username";

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, chatId);
            stmt.setString(2, username);
            stmt.executeUpdate();

        } catch (SQLException e) {
            log.error("Ошибка при сохранении пользователя {}", chatId, e);
        }
    }
}