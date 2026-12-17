package bot;

import model.Movie;
import model.ApiMovie;
import model.Review;
import service.CollectionService;
import service.MovieService;
import service.ReviewService;
import data.UserData;
import service.SharedCollectionService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class BotLogic {

    private final UserData userData;
    private final MovieService movieService;
    private final CollectionService collectionService;
    private final ReviewService reviewService;
    private final SharedCollectionService sharedCollectionService;
    private static final String BOT_USERNAME = "cinemate_moviebot";

    private final Map<Long, UserSession> sessions = new ConcurrentHashMap<>();

    public BotLogic(UserData userData,
                    MovieService movieService,
                    CollectionService collectionService,
                    ReviewService reviewService,
                    SharedCollectionService sharedCollectionService) {
        this.userData = userData;
        this.movieService = movieService;
        this.collectionService = collectionService;
        this.reviewService = reviewService;
        this.sharedCollectionService = sharedCollectionService;
    }

    private UserSession session(long userId) {
        return sessions.computeIfAbsent(userId, id -> new UserSession());
    }

    public BotResponse handleCallback(long userId, String data) {
        if ("main_menu".equals(data)) {
            session(userId).clearState();
            return BotResponse.photo("images/welcome.jpg", "🏠 <b>Главное меню</b>\n\nКуда отправимся?", mainMenu());
        }

        switch (data) {
            case "add_movie": {
                session(userId).setState("AWAITING_TITLE");
                return BotResponse.photo("images/add_movie.jpg",
                        "📝 <b>Введите название фильма:</b>\n<i>(или /start для отмены)</i>",
                        backWithAddKeyboard());
            }
            case "my_movies": {
                String text = collectionService.getUserMovies(userId);
                List<List<Button>> kb = List.of(
                        List.of(new Button("🗑 Удалить фильм", "delete_movie_menu")),
                        List.of(new Button("🔗 Поделиться коллекцией", "share_collection")),
                        List.of(new Button("⬅ Главное меню", "main_menu"))
                );
                return BotResponse.photo("images/my_movies.jpg", text, kb);
            }
            case "random_mine":
                return BotResponse.photo("images/random_mine.jpg",
                        collectionService.getRandomFromUser(userId), backWithAddKeyboard());

            case "local_movies": {
                Map<Integer, String> genres = movieService.getGenres();
                if (genres.isEmpty()) {
                    return BotResponse.photo("images/base_movies.jpg",
                            "В базе пока нет жанров.", backKeyboard());
                }
                return BotResponse.photo("images/base_movies.jpg",
                        "🎬 <b>Выбери жанр:</b>", genreKeyboard(genres));
            }
            case "random_local": {
                Map<Integer, String> genres = movieService.getGenres();
                if (genres.isEmpty()) {
                    return BotResponse.photo("images/random_base.jpg",
                            "В базе пока нет фильмов.", backKeyboard());
                }
                return BotResponse.photo("images/random_base.jpg",
                        "🎲 <b>Выбери жанр для случайного фильма:</b>",
                        genreKeyboardForRandom(genres));
            }
            case "cancel_add":
            case "cancel_delete":
            case "cancel_review": {
                session(userId).clearState();
                return BotResponse.photo("images/action_cancelled.jpg",
                        "🚫 Действие отменено.", mainMenu());
            }
            case "my_reviews": {
                String text = reviewService.getUserReviews(userId);
                List<List<Button>> kb = List.of(
                        List.of(new Button("➕ Написать отзыв", "write_review")),
                        List.of(new Button("🗑 Удалить отзыв", "delete_review_menu")),
                        List.of(new Button("⬅ Главное меню", "main_menu"))
                );
                return BotResponse.photo("images/reviews_list.jpg", text, kb);
            }
            case "write_review": {
                List<Movie> movies = reviewService.getUserMoviesForReview(userId);
                if (movies.isEmpty()) {
                    return BotResponse.photo("images/choose_review_movie.jpg",
                            "У тебя нет фильмов в подборке, нечего оценивать.", backKeyboard());
                }
                session(userId).setState("AWAITING_REVIEW_MOVIE");
                return BotResponse.photo("images/choose_review_movie.jpg",
                        "🎬 Выберите фильм для отзыва:", reviewMovieKeyboard(movies));
            }
            case "delete_review_menu": {
                List<Review> reviews = reviewService.getUserReviewsList(userId);
                if (reviews.isEmpty()) {
                    return BotResponse.photo("images/my_reviews.jpg",
                            "У тебя нет отзывов, нечего удалять.", backKeyboard());
                }
                return BotResponse.photo("images/my_reviews.jpg",
                        "🗑 <b>Выберите отзыв для удаления:</b>", deleteReviewKeyboard(reviews));
            }
            case "delete_movie_menu": {
                List<Movie> userMovies = collectionService.getUserMoviesList(userId);
                if (userMovies.isEmpty()) {
                    return BotResponse.photo("images/delete_movie.jpg",
                            "Твоя подборка пуста, нечего удалять.", backKeyboard());
                }
                session(userId).setState("AWAITING_DELETE");
                return BotResponse.photo("images/delete_movie.jpg",
                        "🗑 <b>Выберите фильм, который хотите удалить:</b>", deleteMovieKeyboard(userId));
            }
            case "share_collection": {
                List<Movie> movies = collectionService.getUserMoviesList(userId);

                if (movies.isEmpty()) {
                    return BotResponse.photo(
                            "images/my_movies.jpg",
                            "Твоя подборка пуста. Добавь фильмы, чтобы поделиться ею.",
                            backKeyboard()
                    );
                }

                String token = sharedCollectionService.createShareToken(userId);

                if (token == null) {
                    return BotResponse.textOnly(
                            "Не удалось создать ссылку. Попробуй ещё раз."
                    );
                }

                String link = "https://t.me/" + BOT_USERNAME + "?start=share_" + token;

                return BotResponse.photo(
                        "images/my_movies.jpg",
                        "🔗 <b>Ссылка на твою подборку готова!</b>\n\n" +
                                "Отправь её другу, чтобы он мог посмотреть твою коллекцию " +
                                "и добавить все фильмы к себе.\n\n" +
                                link,
                        List.of(
                                List.of(new Button("❌ Отозвать ссылку", "revoke_share")),
                                List.of(new Button("⬅ Главное меню", "main_menu"))
                        )
                );
            }

            case "revoke_share": {
                boolean revoked = sharedCollectionService.revokeShare(userId);

                String message = revoked
                        ? "Ссылка на твою подборку отозвана. Теперь она недействительна."
                        : "У тебя нет активной ссылки на подборку.";

                return BotResponse.photo(
                        "images/my_movies.jpg",
                        message,
                        backKeyboard()
                );
            }
            case "help":
                return BotResponse.photo("images/help.jpg", getHelpText(), backKeyboard());
        }

        // динамические callback
        if (data.equals("confirm_add_movie")) {
            ApiMovie apiMovie = session(userId).getTempApiMovie();
            if (apiMovie == null) {
                return BotResponse.textOnly("Не удалось сохранить фильм. Попробуй ещё раз.");
            }
            int movieId = movieService.saveMovie(apiMovie);
            if (movieId == -1) {
                return BotResponse.textOnly("Не удалось сохранить фильм. Попробуй ещё раз.");
            }
            String result = movieService.addMovie(userId, movieId);
            session(userId).clearState();
            session(userId).setTempApiMovie(null);
            return BotResponse.photo("images/welcome.jpg", result, mainMenu());
        }

        if (data.startsWith("revmovie_")) {
            int movieId = Integer.parseInt(data.substring("revmovie_".length()));
            session(userId).setTempMovieId(movieId);
            session(userId).setState("AWAITING_REVIEW_RATING");
            return BotResponse.photo("images/rating.jpg",
                    "⭐ Поставьте оценку фильму от 1 до 10:", ratingKeyboard());
        }

        if (data.startsWith("rating_")) {
            int rating = Integer.parseInt(data.substring("rating_".length()));
            session(userId).setTempRating(rating);
            session(userId).setState("AWAITING_REVIEW_COMMENT");
            return BotResponse.photo("images/write_review.jpg",
                    "✍️ Напишите ваш комментарий к фильму:", backKeyboard());
        }

        if (data.startsWith("delreview_")) {
            int reviewId = Integer.parseInt(data.substring("delreview_".length()));
            String result = reviewService.deleteReview(userId, reviewId);
            return BotResponse.photo("images/reviews_list.jpg", result, backKeyboard());
        }

        if (data.startsWith("add_from_base_")) {
            int movieId = Integer.parseInt(data.substring("add_from_base_".length()));
            String result = movieService.addMovie(userId, movieId);
            return BotResponse.photo("images/welcome.jpg", result, mainMenu());
        }

        if (data.startsWith("delete_")) {
            int movieId = Integer.parseInt(data.substring("delete_".length()));
            return BotResponse.photo("images/my_movies.jpg",
                    collectionService.deleteFromUserCollection(userId, movieId), backKeyboard());
        }

        if (data.startsWith("genre_")) {
            int genreId = Integer.parseInt(data.substring("genre_".length()));
            List<Movie> movies = movieService.getTopMoviesByGenreList(genreId);
            if (movies.isEmpty()) {
                return BotResponse.photo("images/base_movies.jpg",
                        "В этом жанре пока нет фильмов.", backWithAddKeyboard());
            }
            StringBuilder sb = new StringBuilder("🏆 ТОП-10 ФИЛЬМОВ\n\n");
            int position = 1;
            for (Movie m : movies) {
                sb.append(position++).append(". ")
                        .append(m.getTitle()).append(" — ⭐ ")
                        .append(m.getRating()).append("\n");
            }
            return BotResponse.photo("images/base_movies.jpg", sb.toString(), baseMoviesKeyboard(movies));
        }

        if (data.startsWith("random_genre_")) {
            int genreId = Integer.parseInt(data.substring("random_genre_".length()));
            Movie movie = movieService.getRandomFromBaseMovie(genreId);
            if (movie == null) {
                return BotResponse.photo("images/random_base.jpg",
                        "В этом жанре пока нет фильмов.", backWithAddKeyboard());
            }
            String text = "🎬 <b>" + movie.getTitle() + "</b>\n\n"
                    + movie.getDesc() + "\n\n"
                    + "⭐ IMDb: " + movie.getRating();
            return BotResponse.photo("images/random_base.jpg", text, movieFromBaseKeyboard(movie));
        }

        if (data.startsWith("import_shared_")) {
            String token = data.substring("import_shared_".length());

            int imported = sharedCollectionService.importSharedCollection(token, userId);

            if (imported == -1) {
                return BotResponse.photo(
                        "images/welcome.jpg",
                        "Не удалось импортировать подборку. Возможно, ссылка больше не действует.",
                        mainMenu()
                );
            }

            if (imported == -2) {
                return BotResponse.photo(
                        "images/welcome.jpg",
                        "Это твоя собственная подборка. Импортировать её нельзя.",
                        mainMenu()
                );
            }

            return BotResponse.photo(
                    "images/welcome.jpg",
                    "✅ Импорт завершён!\n\n" +
                            "Добавлено новых фильмов: " + imported,
                    mainMenu()
            );
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    public BotResponse handleText(long userId, String username, String text) {
        if (text.equals("/start") || text.startsWith("/start ")) {
            userData.saveUser(userId, username);

            session(userId).clearState();
            session(userId).setTempApiMovie(null);
            session(userId).clearTempReview();

            String[] parts = text.trim().split("\\s+", 2);

            if (parts.length == 2 && parts[1].startsWith("share_")) {
                String token = parts[1].substring("share_".length());

                List<Movie> movies = sharedCollectionService.getSharedMovies(token);

                if (movies == null) {
                    return BotResponse.photo(
                            "images/welcome.jpg",
                            "Не удалось загрузить подборку. Попробуй позже.",
                            mainMenu()
                    );
                }

                if (movies.isEmpty()) {
                    return BotResponse.photo(
                            "images/welcome.jpg",
                            "Эта подборка пока пуста.",
                            mainMenu()
                    );
                }

                StringBuilder sb = new StringBuilder();
                sb.append("🎬 <b>Подборка пользователя CineMate</b>\n\n");

                for (Movie movie : movies) {
                    sb.append("• ").append(movie.getTitle()).append("\n");
                }

                sb.append("\nДобавить все эти фильмы в свою подборку?");

                return BotResponse.photo(
                        "images/my_movies.jpg",
                        sb.toString(),
                        List.of(
                                List.of(new Button("➕ Добавить всю подборку",
                                        "import_shared_" + token)),
                                List.of(new Button("⬅ Главное меню", "main_menu"))
                        )
                );
            }
            String helloText = "👋 <b>Привет!</b> Я — <b>CineMate</b>.\n\n" +
                    "Твой личный кино-помощник. Здесь ты можешь собирать фильмы в свою подборку, " +
                    "искать случайные картины и оставлять отзывы.\n\n" +
                    "👇 <i>Выбирай действие в меню ниже:</i>";

            return BotResponse.photo("images/welcome.jpg", helloText, mainMenu());
        }

        if (text.equals("/help") || text.startsWith("/help@") || text.startsWith("/help ")) {
            return BotResponse.photo("images/help.jpg", getHelpText(), backKeyboard());
        }

        if ("AWAITING_TITLE".equals(session(userId).getState())) {
            if (text.startsWith("/")) {
                session(userId).clearState();
                return BotResponse.photo("images/action_cancelled.jpg",
                        "🚫 Добавление отменено.", mainMenu());
            }

            ApiMovie apiMovie = movieService.findMovieByTitle(text);
            if (apiMovie == null) {
                return BotResponse.photo("images/add_movie.jpg",
                        "😔 Фильм не найден или сервис временно недоступен. Попробуй другое название.",
                        backWithAddKeyboard());
            }

            session(userId).setTempApiMovie(apiMovie);
            session(userId).setState("AWAITING_MOVIE_CONFIRMATION");

            String description = apiMovie.getDescription();
            if (description == null || description.equals("N/A")) {
                description = "Описание отсутствует.";
            }

            String result = "🎬 <b>" + apiMovie.getTitle() + "</b>\n\n"
                    + "📅 Год: " + apiMovie.getYear() + "\n"
                    + "⭐ IMDb: " + apiMovie.getRating() + "\n\n"
                    + description
                    + "\n\nДобавить этот фильм в свою подборку?";

            return BotResponse.photo("images/add_movie.jpg", result, confirmMovieKeyboard());
        }

        if ("AWAITING_REVIEW_COMMENT".equals(session(userId).getState())) {
            int movieId = session(userId).getTempMovieId();
            int rating = session(userId).getTempRating();
            String result = reviewService.addReview(userId, movieId, rating, text);

            session(userId).clearState();
            session(userId).clearTempReview();

            return BotResponse.photo("images/welcome.jpg", result, mainMenu());
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    // ---- клавиатуры (возвращают List<List<Button>>) ----

    private List<List<Button>> mainMenu() {
        return List.of(
                List.of(new Button("➕ Добавить фильм", "add_movie")),
                List.of(new Button("📚 Моя подборка", "my_movies"), new Button("🎲 Случайный из подборки", "random_mine")),
                List.of(new Button("🎬 База фильмов", "local_movies"), new Button("🎰 Случайный из базы", "random_local")),
                List.of(new Button("✍️ Мои отзывы", "my_reviews")),
                List.of(new Button("❔ Справка", "help"))
        );
    }

    private List<List<Button>> confirmMovieKeyboard() {
        return List.of(
                List.of(new Button("✅ Добавить", "confirm_add_movie"), new Button("❌ Отмена", "cancel_add"))
        );
    }

    private List<List<Button>> genreKeyboard(Map<Integer, String> genres) {
        List<List<Button>> rows = new ArrayList<>();
        List<Map.Entry<Integer, String>> entries = new ArrayList<>(genres.entrySet());
        for (int i = 0; i < entries.size(); i += 2) {
            List<Button> row = new ArrayList<>();
            row.add(new Button(entries.get(i).getValue(), "genre_" + entries.get(i).getKey()));
            if (i + 1 < entries.size()) {
                row.add(new Button(entries.get(i + 1).getValue(), "genre_" + entries.get(i + 1).getKey()));
            }
            rows.add(row);
        }
        rows.add(List.of(new Button("⬅ Главное меню", "main_menu")));
        return rows;
    }

    private List<List<Button>> genreKeyboardForRandom(Map<Integer, String> genres) {
        List<List<Button>> rows = new ArrayList<>();
        List<Map.Entry<Integer, String>> entries = new ArrayList<>(genres.entrySet());
        for (int i = 0; i < entries.size(); i += 2) {
            List<Button> row = new ArrayList<>();
            row.add(new Button(entries.get(i).getValue(), "random_genre_" + entries.get(i).getKey()));
            if (i + 1 < entries.size()) {
                row.add(new Button(entries.get(i + 1).getValue(), "random_genre_" + entries.get(i + 1).getKey()));
            }
            rows.add(row);
        }
        rows.add(List.of(new Button("⬅ Главное меню", "main_menu")));
        return rows;
    }

    private List<List<Button>> baseMoviesKeyboard(List<Movie> movies) {
        List<List<Button>> rows = new ArrayList<>();
        for (Movie m : movies) {
            rows.add(List.of(new Button("➕ " + m.getTitle() + " — ⭐ " + m.getRating(),
                    "add_from_base_" + m.getId())));
        }
        rows.add(List.of(new Button("⬅ Назад", "local_movies")));
        rows.add(List.of(new Button("⬅ Главное меню", "main_menu")));
        return rows;
    }

    private List<List<Button>> movieFromBaseKeyboard(Movie movie) {
        return List.of(
                List.of(new Button("➕ Добавить в подборку", "add_from_base_" + movie.getId())),
                List.of(new Button("🎲 Ещё случайный", "random_local")),
                List.of(new Button("⬅ Главное меню", "main_menu"))
        );
    }

    private List<List<Button>> deleteMovieKeyboard(long userId) {
        List<Movie> movies = collectionService.getUserMoviesList(userId);
        List<List<Button>> rows = new ArrayList<>();
        for (Movie m : movies) {
            rows.add(List.of(new Button("❌ " + m.getTitle(), "delete_" + m.getId())));
        }
        rows.add(List.of(new Button("⬅ Назад", "cancel_delete")));
        return rows;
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

    private List<List<Button>> backKeyboard() {
        return List.of(List.of(new Button("⬅ Главное меню", "main_menu")));
    }

    private List<List<Button>> backWithAddKeyboard() {
        return List.of(
                List.of(new Button("➕ Добавить фильм", "add_movie")),
                List.of(new Button("⬅ Главное меню", "main_menu"))
        );
    }

    private String getHelpText() {
        return """
            ❔ <b>Справка CineMate</b>

            🎬 <b>Добавление фильма</b>
            Нажми «Добавить фильм» и введи название.
            Бот найдёт фильм через IMDb и предложит добавить его в твою коллекцию.

            📚 <b>Моя подборка</b>
            Здесь отображаются сохранённые тобой фильмы.
            Ты можешь удалить фильм из коллекции или выбрать случайный фильм из неё.

            🎲 <b>Случайный из подборки</b>
            Бот случайным образом выберет один фильм из твоей личной коллекции.

            🎞 <b>База фильмов</b>
            Выбери жанр, чтобы посмотреть топ-10 фильмов по рейтингу IMDb.

            🎰 <b>Случайный из базы</b>
            Выбери жанр и получи случайный фильм из общей базы.

            ✍️ <b>Мои отзывы</b>
            Здесь можно посмотреть свои отзывы и оценки.
            Чтобы добавить отзыв, выбери фильм из личной коллекции,
            поставь оценку от 1 до 10 и напиши комментарий.

            <b>Команды:</b>
            /start — запуск бота и открытие главного меню.
            /help — показать справку.
            """;
    }
}