package service;

import database.DBConnection;
import model.Review;
import model.Movie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);
    private final DBConnection dbConnection;

    public ReviewService(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    public String getUserReviews(long userId) {
        String sql = "SELECT r.id, m.title, r.rating, r.comment, r.rate_date " +
                "FROM reviews r " +
                "JOIN movies m ON m.id = r.movie_id " +
                "WHERE r.tg_id = ? " +
                "ORDER BY r.rate_date DESC";

        List<Review> reviews = new ArrayList<>();

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    reviews.add(new Review(
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getInt("rating"),
                            rs.getString("comment"),
                            rs.getString("rate_date")
                    ));
                }
            }

        } catch (SQLException e) {
            log.error("Ошибка при получении отзывов для пользователя {}", userId, e);
            return "Ошибка при получении отзывов.";
        }

        if (reviews.isEmpty()) {
            return "У вас пока нет отзывов.";
        }

        StringBuilder sb = new StringBuilder("Ваши отзывы:\n\n");
        for (Review r : reviews) {
            sb.append("🎬 ").append(escapeHtml(r.getMovieTitle()))
                    .append(" — ⭐ ").append(r.getRating())
                    .append("\n").append(escapeHtml(r.getComment())).append("\n\n");
        }
        return sb.toString();
    }

    public List<Review> getUserReviewsList(long userId) {
        String sql = "SELECT r.id, m.title, r.rating, r.comment, r.rate_date " +
                "FROM reviews r " +
                "JOIN movies m ON m.id = r.movie_id " +
                "WHERE r.tg_id = ? " +
                "ORDER BY r.rate_date DESC";

        List<Review> reviews = new ArrayList<>();

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    reviews.add(new Review(
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getInt("rating"),
                            rs.getString("comment"),
                            rs.getString("rate_date")
                    ));
                }
            }

        } catch (SQLException e) {
            log.error("Ошибка при получении списка отзывов пользователя {}", userId, e);
        }
        return reviews;
    }

    public List<Movie> getUserMoviesForReview(long userId) {
        String sql = "SELECT m.id, m.title, m.description, m.imdb_rating " +
                "FROM movies m " +
                "JOIN user_movies um ON um.movie_id = m.id " +
                "WHERE um.tg_id = ?";

        List<Movie> movies = new ArrayList<>();

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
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
        } catch (SQLException e) {
            log.error("Ошибка при получении фильмов для отзыва пользователя {}", userId, e);
        }
        return movies;
    }

    public String deleteReview(long userId, int reviewId) {
        String sql = "DELETE FROM reviews WHERE id = ? AND tg_id = ?";

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setInt(1, reviewId);
            stmt.setLong(2, userId);

            int rows = stmt.executeUpdate();
            if (rows > 0) {
                return "🗑 Отзыв удалён.";
            } else {
                return "Отзыв не найден.";
            }

        } catch (SQLException e) {
            log.error("Ошибка при удалении отзыва {} пользователя {}", reviewId, userId, e);
            return "Ошибка при удалении отзыва.";
        }
    }

    public String addReview(long userId, int movieId, int rating, String comment) {
        String sql = "INSERT INTO reviews (tg_id, movie_id, rating, comment, rate_date) " +
                "VALUES (?, ?, ?, ?, datetime('now'))";

        try (Connection connection = dbConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            stmt.setInt(2, movieId);
            stmt.setInt(3, rating);
            stmt.setString(4, comment);

            stmt.executeUpdate();
            return "✅ Отзыв успешно добавлен!";

        } catch (SQLException e) {
            log.error("Ошибка при добавлении отзыва от пользователя {}", userId, e);
            return "Ошибка при добавлении отзыва.";
        }
    }

    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }

        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}