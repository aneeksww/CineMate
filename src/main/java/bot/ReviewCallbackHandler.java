package bot;

import model.Movie;
import model.Review;
import service.ReviewService;

import java.util.ArrayList;
import java.util.List;

public class ReviewCallbackHandler implements ICallbackHandler {

    private final ReviewService reviewService;

    public ReviewCallbackHandler(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @Override
    public boolean canHandle(String data) {
        return data != null && (
                "my_reviews".equals(data)
                        || "write_review".equals(data)
                        || "delete_review_menu".equals(data)
                        || data.matches("revmovie_[1-9]\\d{0,8}")
                        || data.matches("rating_\\d{1,2}")
                        || data.matches("delreview_[1-9]\\d{0,8}")
        );
    }

    @Override
    public BotResponse handle(long userId, String data, UserSession session) {
        if ("my_reviews".equals(data)) {
            String text = reviewService.getUserReviews(userId);
            List<List<Button>> kb = List.of(
                    List.of(new Button("➕ Написать отзыв", "write_review")),
                    List.of(new Button("🗑 Удалить отзыв", "delete_review_menu")),
                    List.of(new Button("⬅ Главное меню", "main_menu"))
            );
            return BotResponse.photo("images/reviews_list.jpg", text, kb);
        }

        if ("write_review".equals(data)) {
            List<Movie> movies = reviewService.getUserMoviesForReview(userId);
            if (movies.isEmpty()) {
                return BotResponse.photo("images/choose_review_movie.jpg",
                        "У тебя нет фильмов в подборке, нечего оценивать.", BotKeyboards.backKeyboard());
            }
            session.setState(UserSession.State.AWAITING_REVIEW_MOVIE);
            return BotResponse.photo("images/choose_review_movie.jpg",
                    "🎬 Выберите фильм для отзыва:", reviewMovieKeyboard(movies));
        }

        if ("delete_review_menu".equals(data)) {
            List<Review> reviews = reviewService.getUserReviewsList(userId);
            if (reviews.isEmpty()) {
                return BotResponse.photo("images/my_reviews.jpg",
                        "У тебя нет отзывов, нечего удалять.", BotKeyboards.backKeyboard());
            }
            return BotResponse.photo("images/my_reviews.jpg",
                    "🗑 <b>Выберите отзыв для удаления:</b>", deleteReviewKeyboard(reviews));
        }

        if (data.startsWith("revmovie_")) {
            if (session.getState() != UserSession.State.AWAITING_REVIEW_MOVIE) {
                session.clearAll();
                return BotResponse.photo(
                        "images/action_cancelled.jpg",
                        "Сначала выбери фильм для отзыва.",
                        BotKeyboards.backKeyboard()
                );
            }

            int movieId = Integer.parseInt(data.substring("revmovie_".length()));

            boolean movieBelongsToUser = reviewService.getUserMoviesForReview(userId)
                    .stream()
                    .anyMatch(movie -> movie.getId() == movieId);

            if (!movieBelongsToUser) {
                session.clearAll();
                return BotResponse.photo(
                        "images/action_cancelled.jpg",
                        "Этот фильм отсутствует в твоей подборке. Выбери фильм заново.",
                        BotKeyboards.backKeyboard()
                );
            }

            session.setTempMovieId(movieId);
            session.setState(UserSession.State.AWAITING_REVIEW_RATING);

            return BotResponse.photo(
                    "images/rating.jpg",
                    "⭐ Поставьте оценку фильму от 1 до 10:",
                    ratingKeyboard()
            );
        }

        if (data.startsWith("rating_")) {
            if (session.getTempMovieId() == null
                    || session.getState() != UserSession.State.AWAITING_REVIEW_RATING) {
                session.clearAll();
                return BotResponse.photo("images/action_cancelled.jpg",
                        "Сначала выбери фильм для отзыва.", BotKeyboards.backKeyboard());
            }
            int rating = Integer.parseInt(data.substring("rating_".length()));

            if (rating < 1 || rating > 10) {
                return BotResponse.photo(
                        "images/rating.jpg",
                        "Оценка должна быть от 1 до 10. Выбери ещё раз:",
                        ratingKeyboard()
                );
            }
            session.setTempRating(rating);
            session.setState(UserSession.State.AWAITING_REVIEW_COMMENT);
            return BotResponse.photo("images/write_review.jpg",
                    "✍️ Напишите ваш комментарий к фильму:", BotKeyboards.backKeyboard());
        }

        if (data.startsWith("delreview_")) {
            int reviewId = Integer.parseInt(data.substring("delreview_".length()));
            String result = reviewService.deleteReview(userId, reviewId);
            return BotResponse.photo("images/reviews_list.jpg", result, BotKeyboards.backKeyboard());
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    private List<List<Button>> reviewMovieKeyboard(List<Movie> movies) {
        List<List<Button>> rows = new ArrayList<>();
        for (Movie m : movies) {
            rows.add(List.of(new Button("🎬 " + m.getTitle(), "revmovie_" + m.getId())));
        }
        rows.add(List.of(new Button("⬅ Назад", "cancel_review")));
        return rows;
    }

    private List<List<Button>> deleteReviewKeyboard(List<Review> reviews) {
        List<List<Button>> rows = new ArrayList<>();
        for (Review r : reviews) {
            rows.add(List.of(new Button("❌ " + r.getMovieTitle() + " — ⭐ " + r.getRating(),
                    "delreview_" + r.getId())));
        }
        rows.add(List.of(new Button("⬅ Назад", "my_reviews")));
        return rows;
    }

    private List<List<Button>> ratingKeyboard() {
        return List.of(
                List.of(
                        new Button("1", "rating_1"), new Button("2", "rating_2"), new Button("3", "rating_3"),
                        new Button("4", "rating_4"), new Button("5", "rating_5")
                ),
                List.of(
                        new Button("6", "rating_6"), new Button("7", "rating_7"), new Button("8", "rating_8"),
                        new Button("9", "rating_9"), new Button("10", "rating_10")
                ),
                List.of(new Button("❌ Отмена", "cancel_review"))
        );
    }
}