package service;

import database.DbConnection;
import model.Movie;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CollectionService {

    private static final Logger logger =
            LoggerFactory.getLogger(CollectionService.class);

    //список фильмов пользователя
    public String getUserMovies(long userId) {
        String sql = "SELECT m.id, m.title, " +
                "(SELECT g.name FROM movie_genres mg " +
                " JOIN genres g ON g.id = mg.genre_id " +
                " WHERE mg.movie_id = m.id LIMIT 1) AS genre " +
                "FROM movies m " +
                "JOIN user_movies um ON um.movie_id = m.id " +
                "WHERE um.tg_id = ?";
        List<Movie> movies = new ArrayList<>();

        try (Connection connection = DbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                movies.add(new Movie(
                        rs.getInt("id"),
                        rs.getString("title"),
                        rs.getString("genre"),
                        ""
                ));
            }
        } catch (SQLException e) {
            logger.error("Ошибка при получении подборки", e);
            return "Подборка не найдена";
        }

        if (movies.isEmpty()) {
            return "У тебя пока нет фильмов в подборке.";
        }

        StringBuilder sb = new StringBuilder("Твоя подборка:\n\n");
        for (Movie m : movies) {
            sb.append("• ").append(m.getTitle())
                    .append(" (").append(m.getGenre()).append(")\n");
        }
        return sb.toString();
    }

    // случайгый фильм из подборки
    public String getRandomFromUser(long userId) {
        String sql = "SELECT m.id, m.title, " +
                "(SELECT g.name FROM movie_genres mg " +
                " JOIN genres g ON g.id = mg.genre_id " +
                " WHERE mg.movie_id = m.id LIMIT 1) AS genre " +
                "FROM movies m " +
                "JOIN user_movies um ON um.movie_id = m.id " +
                "WHERE um.tg_id = ?";
        List<Movie> movies = new ArrayList<>();

        try (Connection connection = DbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                movies.add(new Movie(
                        rs.getInt("id"),
                        rs.getString("title"),
                        rs.getString("genre"),
                        ""
                ));
            }
        } catch (SQLException e) {
            logger.error("Ошибка при выборе случайного фильма", e);
            return "Случайный фильм не найден";
        }

        if (movies.isEmpty()) {
            return "Подборка пуста — нечего выбирать.";
        }

        Movie m = movies.get(new Random().nextInt(movies.size()));
        return "Случайный из твоей подборки:\n" + m.getTitle() + " (" + m.getGenre() + ")";
    }

    // удаление фильма из подборки
    public String deleteFromUserCollection(long userId, int movieId) {
        String sql = "DELETE FROM user_movies WHERE tg_id = ? AND movie_id = ?";
        try (Connection connection = DbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            stmt.setInt(2, movieId);
            int rows = stmt.executeUpdate();
            if (rows > 0) {
                return "🗑 Фильм удален из подборки.";
            } else {
                return "Фильм не найден в подборке.";
            }
        } catch (SQLException e) {
            logger.error("Ошибка при удалении фильма", e);
            return "Фильм не удален";
        }
    }

    // получение списка фильмов
    public List<Movie> getUserMoviesList(long userId) {
        String sql = "SELECT m.id, m.title, " +
                "(SELECT g.name FROM movie_genres mg " +
                " JOIN genres g ON g.id = mg.genre_id " +
                " WHERE mg.movie_id = m.id LIMIT 1) AS genre " +
                "FROM movies m " +
                "JOIN user_movies um ON um.movie_id = m.id " +
                "WHERE um.tg_id = ?";
        List<Movie> movies = new ArrayList<>();

        try (Connection connection = DbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                movies.add(new Movie(
                        rs.getInt("id"),
                        rs.getString("title"),
                        rs.getString("genre"),
                        ""
                ));
            }
        } catch (SQLException e) {
            logger.error("Ошибка при получении списка фильмов", e);
        }
        return movies;
    }
}