package service;

import bot.CineMateBot;
import database.DbConnection;
import model.Movie;
import model.Review;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ReviewService {

    private static final Logger logger =
            LoggerFactory.getLogger(ReviewService.class);

    // Получить все отзывы пользователя
    public String getUserReviews(long userId) {
        String sql = "SELECT r.id, m.title, r.rating, r.comment, r.rate_date " +
                "FROM reviews r " +
                "JOIN movies m ON m.id = r.movie_id " +
                "WHERE r.tg_id = ? " +
                "ORDER BY r.rate_date DESC";
        List<Review> Reviews = new ArrayList<>();

        try (Connection connection = DbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                Reviews.add(new Review(
                        rs.getInt("id"),
                        rs.getString("title"),
                        rs.getInt("rating"),
                        rs.getString("comment"),
                        rs.getString("rate_date")
                ));
            }
        } catch (SQLException e) {
            logger.error("Ошибка при получении отзывов", e);
            return "Отзыв не был получен";
        }

        if (Reviews.isEmpty()) {
            return "✍️ У тебя пока нет отзывов.";
        }

        StringBuilder sb = new StringBuilder("✍️ <b>Твои отзывы:</b>\n\n");
        for (Review r : Reviews) {
            sb.append("🎬 <b>").append(r.getMovieTitle()).append("</b>\n")
                    .append("⭐ Оценка: <b>").append(r.getRating()).append("/10</b>\n");
            if (r.getComment() != null && !r.getComment().isEmpty()) {
                sb.append("💬 ").append(r.getComment()).append("\n");
            }
            if (r.getRateDate() != null) {
                sb.append("<i>📅 ").append(r.getRateDate()).append("</i>\n");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    // Сохранение нового отзыва
    public String addReview(long userId, int movieId, int rating, String comment) {
        String sql = "INSERT INTO reviews (tg_id, movie_id, rating, comment) VALUES (?, ?, ?, ?)";
        try (Connection connection = DbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            stmt.setInt(2, movieId);
            stmt.setInt(3, rating);
            stmt.setString(4, comment);
            stmt.executeUpdate();
            return "✅ Спасибо! Твой отзыв сохранен.";
        } catch (SQLException e) {
            logger.error("Ошибка при сохранении отзывов", e);
            return "Отзыв не был сохранен";
        }
    }

    // Получить фильмы из подборки пользователя (для оценки)
    public List<Movie> getUserMoviesForReview(long userId) {
        String sql = "SELECT m.id, m.title FROM movies m " +
                "JOIN user_movies um ON um.movie_id = m.id " +
                "WHERE um.tg_id = ?";
        List<Movie> movies = new ArrayList<>();
        try (Connection connection = DbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                movies.add(new Movie(rs.getInt("id"), rs.getString("title"), "", ""));
            }
        } catch (SQLException e) {
            logger.error("Ошибка при получении фильма из подборки пользователя", e);
        }
        return movies;
    }
}