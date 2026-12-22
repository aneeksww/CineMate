
package repository;

import model.Movie;

import java.sql.ResultSet;
import java.sql.SQLException;

public final class MovieRowMapper {

    private MovieRowMapper() {
    }

    public static Movie map(ResultSet rs) throws SQLException {
        return new Movie(
                rs.getInt("id"),
                rs.getString("title"),
                "Неизвестно",
                rs.getString("description"),
                String.valueOf(rs.getDouble("imdb_rating"))
        );
    }
}
