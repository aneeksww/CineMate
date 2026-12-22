
package bot;

import model.Movie;
import model.ApiMovie;
import service.CollectionService;
import service.MovieService;
import service.ReviewService;
import data.UserData;
import service.SharedCollectionService;
import repository.AddMovieResult;
import repository.SaveMovieResult;
import service.MovieSearchResult;
import service.MovieSearchStatus;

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

    public BotLogic(
            UserData userData,
            MovieService movieService,
            CollectionService collectionService,
            ReviewService reviewService,
            SharedCollectionService sharedCollectionService,
            String botUsername
    ) {
        this.userData = userData;
        this.movieService = movieService;
        this.collectionService = collectionService;
        this.reviewService = reviewService;
        this.sharedCollectionService = sharedCollectionService;

        this.handlers = List.of(
                new ReviewCallbackHandler(reviewService),
                new BaseMovieCallbackHandler(movieService),
                new CollectionCallbackHandler(
                        botUsername,
                        collectionService,
                        sharedCollectionService
                )
        );
    }

    private UserSession session(long userId) {
        return sessions.computeIfAbsent(userId, id -> new UserSession());
    }

    public BotResponse handleCallback(long userId, String data) {

        if (data == null) {
            return BotResponse.textOnly("Неизвестная команда.");
        }

        UserSession currentSession = session(userId);

        BotResponse commonResponse = handleCommonCallback(
                userId,
                data,
                currentSession
        );

        if (commonResponse != null) {
            return commonResponse;
        }

        for (ICallbackHandler handler : handlers) {
            if (handler.canHandle(data)) {
                return handler.handle(userId, data, currentSession);
            }
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    private BotResponse handleCommonCallback(
            long userId,
            String data,
            UserSession currentSession
    ) {
        switch (data) {
            case "main_menu":
                return handleMainMenu(currentSession);

            case "add_movie":
                return handleAddMovie(currentSession);

            case "cancel_add":
            case "cancel_delete":
            case "cancel_review":
                return handleCancel(currentSession);

            case "help":
                return handleHelp();

            case "confirm_add_movie":
                return handleConfirmAddMovie(userId, currentSession);

            default:
                return null;
        }
    }

    private BotResponse handleMainMenu(UserSession currentSession) {
        currentSession.clearAll();

        return BotResponse.photo(
                "images/welcome.jpg",
                "🏠 <b>Главное меню</b>\n\nКуда отправимся?",
                BotKeyboards.mainMenu()
        );
    }

    private BotResponse handleAddMovie(UserSession currentSession) {
        currentSession.setState(UserSession.State.AWAITING_TITLE);

        return BotResponse.photo(
                "images/add_movie.jpg",
                "📝 <b>Введите название фильма:</b>\n<i>(или /start для отмены)</i>",
                BotKeyboards.backWithAddKeyboard()
        );
    }

    private BotResponse handleCancel(UserSession currentSession) {
        currentSession.clearAll();

        return BotResponse.photo(
                "images/action_cancelled.jpg",
                "🚫 Действие отменено.",
                BotKeyboards.mainMenu()
        );
    }

    private BotResponse handleHelp() {
        return BotResponse.photo(
                "images/help.jpg",
                getHelpText(),
                BotKeyboards.backKeyboard()
        );
    }

    private BotResponse handleConfirmAddMovie(
            long userId,
            UserSession currentSession
    ) {
        if (currentSession.getState()
                != UserSession.State.AWAITING_MOVIE_CONFIRMATION
                || currentSession.getTempApiMovie() == null) {

            currentSession.clearAll();

            return BotResponse.photo(
                    "images/action_cancelled.jpg",
                    "Сначала найди фильм и подтверди его добавление.",
                    BotKeyboards.mainMenu()
            );
        }

        ApiMovie apiMovie = currentSession.getTempApiMovie();

        SaveMovieResult saveResult = movieService.saveMovie(apiMovie);

        if (saveResult == null || !saveResult.isSuccess()) {
            return BotResponse.textOnly(
                    "Не удалось сохранить фильм. Попробуй ещё раз."
            );
        }

        int movieId = saveResult.getMovieId();

        AddMovieResult result = movieService.addMovie(userId, movieId);

        currentSession.clearAll();

        if (result == null) {
            return BotResponse.photo(
                    "images/welcome.jpg",
                    "Не удалось добавить фильм. Попробуй ещё раз.",
                    BotKeyboards.mainMenu()
            );
        }

        String message = AddMovieMessages.getMessage(result);

        return BotResponse.photo(
                "images/welcome.jpg",
                message,
                BotKeyboards.mainMenu()
        );
    }

    public BotResponse handleText(long userId, String username, String text) {

        if (text == null) {
            return BotResponse.textOnly("Не удалось обработать сообщение.");
        }

        if (text.equals("/start") || text.startsWith("/start ")) {
            return handleStart(userId, username, text);
        }

        if (text.equals("/help")
                || text.startsWith("/help@")
                || text.startsWith("/help ")) {
            return handleHelp();
        }

        if (session(userId).getState() == UserSession.State.AWAITING_TITLE) {
            return handleMovieTitleInput(userId, text);
        }

        if (session(userId).getState()
                == UserSession.State.AWAITING_REVIEW_COMMENT) {
            return handleReviewComment(userId, text);
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    private BotResponse handleStart(long userId, String username, String text) {
        userData.saveUser(userId, username);
        session(userId).clearAll();

        String[] parts = text.trim().split("\\s+", 2);

        if (parts.length == 2 && parts[1].startsWith("share_")) {
            String token = parts[1].substring("share_".length());
            return handleSharedCollection(token);
        }

        String helloText = "👋 <b>Привет!</b> Я — <b>CineMate</b>.\n\n"
                + "Твой личный кино-помощник. Здесь ты можешь собирать фильмы в свою подборку, "
                + "искать случайные картины и оставлять отзывы.\n\n"
                + "👇 <i>Выбирай действие в меню ниже:</i>";

        return BotResponse.photo(
                "images/welcome.jpg",
                helloText,
                BotKeyboards.mainMenu()
        );
    }

    private BotResponse handleSharedCollection(String token) {

        if (!sharedCollectionService.tokenExists(token)) {
            return BotResponse.photo(
                    "images/welcome.jpg",
                    "Ссылка недействительна или была отозвана.",
                    BotKeyboards.mainMenu()
            );
        }

        List<Movie> movies = sharedCollectionService.getSharedMovies(token);

        if (movies == null) {
            return BotResponse.photo(
                    "images/welcome.jpg",
                    "Не удалось загрузить подборку. Попробуй позже.",
                    BotKeyboards.mainMenu()
            );
        }

        if (movies.isEmpty()) {
            return BotResponse.photo(
                    "images/welcome.jpg",
                    "Эта подборка пока пуста.",
                    BotKeyboards.mainMenu()
            );
        }

        StringBuilder sb = new StringBuilder();
        sb.append("🎬 <b>Подборка пользователя CineMate</b>\n\n");

        for (Movie movie : movies) {
            sb.append("• ")
                    .append(HtmlUtils.escape(movie.getTitle()))
                    .append("\n");
        }

        sb.append("\nДобавить все эти фильмы в свою подборку?");

        return BotResponse.photo(
                "images/my_movies.jpg",
                sb.toString(),
                BotKeyboards.withMainMenu(
                        List.of(
                                List.of(new Button(
                                        "➕ Добавить всю подборку",
                                        "import_shared_" + token
                                ))
                        )
                )
        );
    }

    private BotResponse handleMovieTitleInput(long userId, String text) {

        if (text.startsWith("/")) {
            return cancelInput(userId, "🚫 Добавление отменено.");
        }

        String title = text.trim();

        if (title.isEmpty()) {
            return BotResponse.photo(
                    "images/add_movie.jpg",
                    "⚠️ Введи название фильма.",
                    BotKeyboards.backWithAddKeyboard()
            );
        }

        MovieSearchResult searchResult =
                movieService.searchMovieByTitle(title);

        if (searchResult == null || searchResult.getStatus() == null) {
            return movieSearchError(
                    "⚠️ Не удалось выполнить поиск. Попробуй ещё раз позже."
            );
        }

        if (searchResult.getStatus() == MovieSearchStatus.NOT_FOUND) {
            return movieSearchError(
                    "😔 Фильм не найден. Проверь название и попробуй ещё раз."
            );
        }

        if (searchResult.getStatus() == MovieSearchStatus.ERROR) {
            return movieSearchError(
                    "⚠️ Сервис поиска временно недоступен. Попробуй ещё раз позже."
            );
        }

        ApiMovie apiMovie = searchResult.getMovie();

        if (apiMovie == null) {
            return movieSearchError(
                    "⚠️ Не удалось получить информацию о фильме. Попробуй ещё раз."
            );
        }

        session(userId).setTempApiMovie(apiMovie);
        session(userId).setState(
                UserSession.State.AWAITING_MOVIE_CONFIRMATION
        );

        String description = apiMovie.getDescription();

        if (description == null || description.equals("N/A")) {
            description = "Описание отсутствует.";
        }

        String result = "🎬 <b>"
                + HtmlUtils.escape(apiMovie.getTitle())
                + "</b>\n\n"
                + "📅 Год: "
                + HtmlUtils.escape(apiMovie.getYear())
                + "\n"
                + "⭐ IMDb: "
                + HtmlUtils.escape(apiMovie.getRating())
                + "\n\n"
                + HtmlUtils.escape(description)
                + "\n\nДобавить этот фильм в свою подборку?";

        return BotResponse.photo(
                "images/add_movie.jpg",
                result,
                confirmMovieKeyboard()
        );
    }

    private BotResponse movieSearchError(String message) {
        return BotResponse.photo(
                "images/add_movie.jpg",
                message,
                BotKeyboards.backWithAddKeyboard()
        );
    }

    private BotResponse handleReviewComment(long userId, String text) {

        if (text.startsWith("/")) {
            return cancelInput(userId, "🚫 Добавление отзыва отменено.");
        }

        Integer movieId = session(userId).getTempMovieId();
        Integer rating = session(userId).getTempRating();

        if (movieId == null || rating == null) {
            session(userId).clearAll();

            return BotResponse.photo(
                    "images/action_cancelled.jpg",
                    "Не удалось сохранить отзыв: фильм или оценка не выбраны.",
                    BotKeyboards.mainMenu()
            );
        }

        String result = reviewService.addReview(
                userId,
                movieId,
                rating,
                text
        );

        session(userId).clearAll();

        return BotResponse.photo(
                "images/welcome.jpg",
                result,
                BotKeyboards.mainMenu()
        );
    }

    private BotResponse cancelInput(long userId, String message) {
        session(userId).clearAll();

        return BotResponse.photo(
                "images/action_cancelled.jpg",
                message,
                BotKeyboards.mainMenu()
        );
    }

    private List<List<Button>> confirmMovieKeyboard() {
        return List.of(
                List.of(
                        new Button("✅ Добавить", "confirm_add_movie"),
                        new Button("❌ Отмена", "cancel_add")
                )
        );
    }

    private String getHelpText() {
        return """
                ❔ <b>Справка CineMate</b>

                🎬 <b>Добавление фильма</b>
                Нажми «Добавить фильм» и введи название.
                Бот найдёт фильм через OMDb и предложит добавить его в твою коллекцию.

                📚 <b>Моя подборка</b>
                Здесь отображаются сохранённые тобой фильмы.
                Ты можешь удалить фильм из коллекции, выбрать случайный фильм или поделиться коллекцией.

                🎲 <b>Случайный из подборки</b>
                Бот случайным образом выберет один фильм из твоей личной коллекции.

                🎞 <b>База фильмов</b>
                Выбери жанр, чтобы посмотреть топ-10 фильмов по рейтингу IMDb.

                🎰 <b>Случайный из базы</b>
                Выбери жанр и получи случайный фильм из общей базы.

                ✍️ <b>Мои отзывы</b>
                Здесь можно посмотреть свои отзывы и оценки, удалить отзыв.
                Чтобы добавить отзыв, выбери фильм из личной коллекции,
                поставь оценку от 1 до 10 и напиши комментарий.

                <b>Команды:</b>
                /start — запуск бота и открытие главного меню.
                /help — показать справку.
                """;
    }
}
