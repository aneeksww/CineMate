package bot;

import model.Movie;
import model.ApiMovie;
import service.CollectionService;
import service.MovieService;
import service.ReviewService;
import data.UserData;
import service.SharedCollectionService;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class BotLogic {

    private final UserData userData;
    private final MovieService movieService;
    private final CollectionService collectionService;
    private final ReviewService reviewService;
    private final SharedCollectionService sharedCollectionService;

    private final Map<Long, UserSession> sessions = new ConcurrentHashMap<>();
    private final List<ICallbackHandler> handlers;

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

        this.handlers = List.of(
                new ReviewCallbackHandler(reviewService),
                new BaseMovieCallbackHandler(movieService),
                new CollectionCallbackHandler(collectionService, sharedCollectionService)
        );
    }

    private UserSession session(long userId) {
        return sessions.computeIfAbsent(userId, id -> new UserSession());
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    public BotResponse handleCallback(long userId, String data) {
        if ("main_menu".equals(data)) {
            session(userId).clearAll();
            return BotResponse.photo("images/welcome.jpg",
                    "🏠 <b>Главное меню</b>\n\nКуда отправимся?", mainMenu());
        }

        switch (data) {
            case "add_movie": {
                session(userId).setState(UserSession.State.AWAITING_TITLE);
                return BotResponse.photo("images/add_movie.jpg",
                        "📝 <b>Введите название фильма:</b>\n<i>(или /start для отмены)</i>",
                        backWithAddKeyboard());
            }
            case "cancel_add":
            case "cancel_delete":
            case "cancel_review": {
                session(userId).clearAll();
                return BotResponse.photo("images/action_cancelled.jpg",
                        "🚫 Действие отменено.", mainMenu());
            }
            case "help":
                return BotResponse.photo("images/help.jpg", getHelpText(), backKeyboard());
        }

        if ("confirm_add_movie".equals(data)) {
            ApiMovie apiMovie = session(userId).getTempApiMovie();
            if (apiMovie == null) {
                return BotResponse.textOnly("Не удалось сохранить фильм. Попробуй ещё раз.");
            }
            int movieId = movieService.saveMovie(apiMovie);
            if (movieId == -1) {
                return BotResponse.textOnly("Не удалось сохранить фильм. Попробуй ещё раз.");
            }
            String result = movieService.addMovie(userId, movieId);
            session(userId).clearAll();
            return BotResponse.photo("images/welcome.jpg", result, mainMenu());
        }

        UserSession session = session(userId);
        for (ICallbackHandler handler : handlers) {
            if (handler.canHandle(data)) {
                return handler.handle(userId, data, session);
            }
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    public BotResponse handleText(long userId, String username, String text) {
        if (text.equals("/start") || text.startsWith("/start ")) {
            userData.saveUser(userId, username);
            session(userId).clearAll();

            String[] parts = text.trim().split("\\s+", 2);

            if (parts.length == 2 && parts[1].startsWith("share_")) {
                String token = parts[1].substring("share_".length());
                List<Movie> movies = sharedCollectionService.getSharedMovies(token);

                if (movies == null) {
                    return BotResponse.photo("images/welcome.jpg",
                            "Не удалось загрузить подборку. Попробуй позже.", mainMenu());
                }
                if (movies.isEmpty()) {
                    return BotResponse.photo("images/welcome.jpg",
                            "Эта подборка пока пуста.", mainMenu());
                }

                StringBuilder sb = new StringBuilder();
                sb.append("🎬 <b>Подборка пользователя CineMate</b>\n\n");
                for (Movie movie : movies) {
                    sb.append("• ").append(escapeHtml(movie.getTitle())).append("\n");
                }
                sb.append("\nДобавить все эти фильмы в свою подборку?");

                return BotResponse.photo("images/my_movies.jpg", sb.toString(),
                        List.of(
                                List.of(new Button("➕ Добавить всю подборку",
                                        "import_shared_" + token)),
                                List.of(new Button("⬅ Главное меню", "main_menu"))
                        ));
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

        if (session(userId).getState() == UserSession.State.AWAITING_TITLE) {
            if (text.startsWith("/")) {
                session(userId).clearAll();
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
            session(userId).setState(UserSession.State.AWAITING_MOVIE_CONFIRMATION);

            String description = apiMovie.getDescription();
            if (description == null || description.equals("N/A")) {
                description = "Описание отсутствует.";
            }

            String result = "🎬 <b>" + escapeHtml(apiMovie.getTitle()) + "</b>\n\n"
                    + "📅 Год: " + escapeHtml(apiMovie.getYear()) + "\n"
                    + "⭐ IMDb: " + escapeHtml(apiMovie.getRating()) + "\n\n"
                    + escapeHtml(description)
                    + "\n\nДобавить этот фильм в свою подборку?";

            return BotResponse.photo("images/add_movie.jpg", result, confirmMovieKeyboard());
        }

        if (session(userId).getState() == UserSession.State.AWAITING_REVIEW_COMMENT) {
            if (text.startsWith("/")) {
                session(userId).clearAll();
                return BotResponse.photo("images/action_cancelled.jpg",
                        "🚫 Добавление отзыва отменено.", mainMenu());
            }

            Integer movieId = session(userId).getTempMovieId();
            Integer rating = session(userId).getTempRating();
            if (movieId == null || rating == null) {
                session(userId).clearAll();
                return BotResponse.photo("images/action_cancelled.jpg",
                        "Не удалось сохранить отзыв: фильм или оценка не выбраны.", mainMenu());
            }

            String result = reviewService.addReview(userId, movieId, rating, escapeHtml(text));
            session(userId).clearAll();
            return BotResponse.photo("images/welcome.jpg", result, mainMenu());
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    // ---- клавиатуры для простых кейсов ----

    private List<List<Button>> confirmMovieKeyboard() {
        return List.of(
                List.of(new Button("✅ Добавить", "confirm_add_movie"),
                        new Button("❌ Отмена", "cancel_add"))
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

    private List<List<Button>> mainMenu() {
        return List.of(
                List.of(new Button("➕ Добавить фильм", "add_movie")),
                List.of(new Button("📚 Моя подборка", "my_movies"),
                        new Button("🎲 Случайный из подборки", "random_mine")),
                List.of(new Button("🎬 База фильмов", "local_movies"),
                        new Button("🎰 Случайный из базы", "random_local")),
                List.of(new Button("✍️ Мои отзывы", "my_reviews")),
                List.of(new Button("❔ Справка", "help"))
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