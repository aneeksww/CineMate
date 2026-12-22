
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
                        || "cancel_review".equals(data)
                        || data.matches("revmovie_[1-9]\\d{0,8}")
                        || data.matches("rating_\\d{1,2}")
                        || data.matches("delreview_[1-9]\\d{0,8}")
        );
    }

    @Override
    public BotResponse handle(long userId, String data, UserSession session) {

        if (!canHandle(data)) {
            return BotResponse.textOnly("Неизвестная команда.");
        }

        if ("cancel_review".equals(data)) {
            session.clearAll();
            return BotResponse.photo(
                    "images/action_cancelled.jpg",
                    "Действие отменено.",
                    BotKeyboards.backKeyboard()
            );
        }

        if ("my_reviews".equals(data)) {
            session.clearAll();

            String text = reviewService.getUserReviews(userId);

            List<List<Button>> kb = List.of(
                    List.of(new Button("➕ Написать отзыв", "write_review")),
                    List.of(new Button("🗑 Удалить отзыв", "delete_review_menu")),
                    List.of(new Button("⬅ Главное меню", "main_menu"))
            );

            return BotResponse.photo("images/reviews_list.jpg", text, kb);
        }

        if ("write_review".equals(data)) {
            session.clearAll();

            List<Movie> movies = reviewService.getUserMoviesForReview(userId);

            if (movies == null || movies.isEmpty()) {
                return BotResponse.photo(
                        "images/choose_review_movie.jpg",
                        "У тебя нет фильмов в подборке, нечего оценивать.",
                        BotKeyboards.backKeyboard()
                );
            }

            session.setState(UserSession.State.AWAITING_REVIEW_MOVIE);

            return BotResponse.photo(
                    "images/choose_review_movie.jpg",
                    "🎬 Выберите фильм для отзыва:",
                    reviewMovieKeyboard(movies)
            );
        }

        if ("delete_review_menu".equals(data)) {
            session.clearAll();

            List<Review> reviews = reviewService.getUserReviewsList(userId);

            if (reviews == null || reviews.isEmpty()) {
                return BotResponse.photo(
                        "images/my_reviews.jpg",
                        "У тебя нет отзывов, нечего удалять.",
                        BotKeyboards.backKeyboard()
                );
            }

            session.setState(UserSession.State.AWAITING_REVIEW_DELETE);

            return BotResponse.photo(
                    "images/my_reviews.jpg",
                    "🗑 <b>Выберите отзыв для удаления:</b>",
                    deleteReviewKeyboard(reviews)
            );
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

            List<Movie> movies = reviewService.getUserMoviesForReview(userId);

            boolean movieBelongsToUser = movies != null && movies.stream()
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

                return BotResponse.photo(
                        "images/action_cancelled.jpg",
                        "Сначала выбери фильм для отзыва.",
                        BotKeyboards.backKeyboard()
                );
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

            return BotResponse.photo(
                    "images/write_review.jpg",
                    "✍️ Напишите ваш комментарий к фильму:",
                    BotKeyboards.backKeyboard()
            );
        }

        if (data.startsWith("delreview_")) {
            if (session.getState() != UserSession.State.AWAITING_REVIEW_DELETE) {
                session.clearAll();

                return BotResponse.photo(
                        "images/action_cancelled.jpg",
                        "Сначала открой меню удаления отзывов.",
                        BotKeyboards.backKeyboard()
                );
            }

            int reviewId = Integer.parseInt(data.substring("delreview_".length()));

            List<Review> reviews = reviewService.getUserReviewsList(userId);

            boolean reviewBelongsToUser = reviews != null && reviews.stream()
                    .anyMatch(review -> review.getId() == reviewId);

            if (!reviewBelongsToUser) {
                session.clearAll();

                return BotResponse.photo(
                        "images/action_cancelled.jpg",
                        "Этот отзыв отсутствует в твоём списке.",
                        BotKeyboards.backKeyboard()
                );
            }

            String result = reviewService.deleteReview(userId, reviewId);

            session.clearAll();

            return BotResponse.photo(
                    "images/reviews_list.jpg",
                    result,
                    BotKeyboards.backKeyboard()
            );
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    private List<List<Button>> reviewMovieKeyboard(List<Movie> movies) {
        List<List<Button>> rows = new ArrayList<>();

        for (Movie movie : movies) {
            rows.add(List.of(
                    new Button("🎬 " + movie.getTitle(), "revmovie_" + movie.getId())
            ));
        }

        rows.add(List.of(new Button("⬅ Назад", "cancel_review")));

        return rows;
    }

    private List<List<Button>> deleteReviewKeyboard(List<Review> reviews) {
        List<List<Button>> rows = new ArrayList<>();

        for (Review review : reviews) {
            rows.add(List.of(
                    new Button(
                            "❌ " + review.getMovieTitle() + " — ⭐ " + review.getRating(),
                            "delreview_" + review.getId()
                    )
            ));
        }

        rows.add(List.of(new Button("⬅ Назад", "my_reviews")));

        return rows;
    }

    private List<List<Button>> ratingKeyboard() {
        return List.of(
                List.of(
                        new Button("1", "rating_1"),
                        new Button("2", "rating_2"),
                        new Button("3", "rating_3"),
                        new Button("4", "rating_4"),
                        new Button("5", "rating_5")
                ),
                List.of(
                        new Button("6", "rating_6"),
                        new Button("7", "rating_7"),
                        new Button("8", "rating_8"),
                        new Button("9", "rating_9"),
                        new Button("10", "rating_10")
                ),
                List.of(new Button("❌ Отмена", "cancel_review"))
        );
    }
}
