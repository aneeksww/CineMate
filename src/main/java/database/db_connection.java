
package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Statement;

public class db_connection {

    private static final String URL = "jdbc:sqlite:cinemate.db";

    public static Connection getConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(URL);

        connection.createStatement().execute("PRAGMA foreign_keys = ON");

        return connection;
    }

    public static void initializeDatabase() throws SQLException {

        try (InputStream input = db_connection.class
                .getResourceAsStream("/init.sql")) {

            if (input == null) {
                throw new SQLException("init.sql not found");
            }

            String sql = new String(
                    input.readAllBytes(),
                    StandardCharsets.UTF_8
            );

            try (Connection connection = getConnection();
                 Statement statement = connection.createStatement()) {

                String[] queries = sql.split(";");

                for (String query : queries) {
                    if (!query.isBlank()) {
                        statement.execute(query);
                    }
                }
            }

        } catch (java.io.IOException e) {
            throw new SQLException("Failed to read init.sql", e);
        }
    }
}



