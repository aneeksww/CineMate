package service;

import database.DB_connection;
import model.Movie;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CollectionService {

    private final DB_connection dbConnection;

    public CollectionService(DB_connection dbConnection) {
        this.dbConnection = dbConnection;
    }

    public CollectionService() {
        this(new DB_connection());
    }

    public String getUserMovies(long userId) {
        String sql = "SELECT m.id, m.title, m.description, m.imdb_rating " +
                "FROM movies m " +
                "JOIN user_movies um ON um.movie_id = m.id " +
                "WHERE um.tg_id = ?";

        List<Movie> movies = new ArrayList<>();

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                // ИСПРАВЛЕНО: передаем genre и rating в правильном порядке
                movies.add(new Movie(
                        rs.getInt("id"),
                        rs.getString("title"),
                        "Неизвестно", // genre (в SQL его нет)
                        rs.getString("description"),
                        String.valueOf(rs.getDouble("imdb_rating"))
                ));
            }

        } catch (SQLException e) {
            logger.error("Ошибка при получении подборки", e);
            return "Подборка не найдена";
        }

        if (movies.isEmpty()) {
            return "В вашей подборке пока нет фильмов.";
        }

        StringBuilder sb = new StringBuilder("Ваша подборка:\n\n");
        for (Movie m : movies) {
            sb.append("🎬 ").append(m.getTitle())
                    .append(" — ⭐ ").append(m.getRating()).append("\n");
        }
        return sb.toString();
    }

    public String getRandomFromUser(long userId) {
        String sql = "SELECT m.title, m.description, m.imdb_rating " +
                "FROM movies m " +
                "JOIN user_movies um ON um.movie_id = m.id " +
                "WHERE um.tg_id = ? " +
                "ORDER BY RANDOM() LIMIT 1";

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return "🎬 " + rs.getString("title") + "\n\n" +
                        rs.getString("description") + "\n\n" +
                        "⭐ IMDb: " + rs.getDouble("imdb_rating");
            }

        } catch (SQLException e) {
            logger.error("Ошибка при выборе случайного фильма", e);
            return "Случайный фильм не найден";
        }
        return "В вашей подборке нет фильмов.";
    }

    public String deleteFromUserCollection(long userId, int movieId) {
        String sql = "DELETE FROM user_movies WHERE tg_id = ? AND movie_id = ?";

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            stmt.setInt(2, movieId);

            int rows = stmt.executeUpdate();
            if (rows > 0) {
                return "Фильм удален из подборки.";
            } else {
                return "Фильм не найден в подборке.";
            }

        } catch (SQLException e) {
            logger.error("Ошибка при удалении фильма", e);
            return "Фильм не удален";
        }
    }

    public List<Movie> getUserMoviesList(long userId) {
        String sql = "SELECT m.id, m.title, m.description, m.imdb_rating " +
                "FROM movies m " +
                "JOIN user_movies um ON um.movie_id = m.id " +
                "WHERE um.tg_id = ?";

        List<Movie> movies = new ArrayList<>();

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                movies.add(new Movie(
                        rs.getInt("id"),
                        rs.getString("title"),
                        "Неизвестно", // genre
                        rs.getString("description"),
                        String.valueOf(rs.getDouble("imdb_rating"))
                ));
            }
        } catch (SQLException e) {
            logger.error("Ошибка при получении списка фильмов", e);
        }
        return movies;
    }
}