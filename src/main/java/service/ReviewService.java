package service;

import model.Review;
import model.Movie;
import repository.IMovieRepository;
import util.HtmlUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);

    private final IMovieRepository movieRepository;

    public ReviewService(IMovieRepository movieRepository) {
        this.movieRepository = movieRepository;
    }

    public String getUserReviews(long userId) {
        List<Review> reviews = movieRepository.getUserReviews(userId);

        if (reviews == null) {
            return "Ошибка при получении отзывов.";
        }

        if (reviews.isEmpty()) {
            return "У вас пока нет отзывов.";
        }

        StringBuilder sb = new StringBuilder("Ваши отзывы:\n\n");

        for (Review r : reviews) {
            sb.append("🎬 ").append(HtmlUtils.escape(r.getMovieTitle()))
                    .append(" — ⭐ ").append(r.getRating())
                    .append("\n").append(HtmlUtils.escape(r.getComment()))
                    .append("\n\n");
        }

        return sb.toString();
    }

    public List<Review> getUserReviewsList(long userId) {
        List<Review> reviews = movieRepository.getUserReviews(userId);
        return reviews == null ? new ArrayList<>() : reviews;
    }

    public List<Movie> getUserMoviesForReview(long userId) {
        return movieRepository.getUserMoviesForReview(userId);
    }

    public boolean userHasMovie(long userId, int movieId) {
        return movieRepository.userHasMovie(userId, movieId);
    }

    public boolean userOwnsReview(long userId, int reviewId) {
        return movieRepository.userOwnsReview(userId, reviewId);
    }

    public String deleteReview(long userId, int reviewId) {
        int result = movieRepository.deleteReview(userId, reviewId);

        if (result > 0) {
            return "🗑 Отзыв удалён.";
        }

        if (result == 0) {
            return "Отзыв не найден.";
        }

        log.error("Не удалось удалить отзыв {} пользователя {}", reviewId, userId);
        return "Ошибка при удалении отзыва.";
    }

    public String addReview(long userId, int movieId, int rating, String comment) {
        boolean added = movieRepository.addReview(userId, movieId, rating, comment);

        if (added) {
            return "✅ Отзыв успешно добавлен!";
        }

        log.error("Не удалось добавить отзыв от пользователя {}", userId);
        return "Ошибка при добавлении отзыва.";
    }
}