package bot;

import model.Movie;
import service.CollectionService;
import service.ImportResult;
import service.SharedCollectionService;

import java.util.ArrayList;
import java.util.List;

public class CollectionCallbackHandler implements ICallbackHandler {

    private final String botUsername;
    private final CollectionService collectionService;
    private final SharedCollectionService sharedCollectionService;

    public CollectionCallbackHandler(
            String botUsername,
            CollectionService collectionService,
            SharedCollectionService sharedCollectionService
    ) {
        this.botUsername = botUsername;
        this.collectionService = collectionService;
        this.sharedCollectionService = sharedCollectionService;
    }

    @Override
    public boolean canHandle(String data) {
        return data != null && (
                "my_movies".equals(data)
                        || "random_mine".equals(data)
                        || "delete_movie_menu".equals(data)
                        || data.matches("delete_[1-9]\\d{0,8}")
                        || "share_collection".equals(data)
                        || "revoke_share".equals(data)
                        || data.startsWith("import_shared_")
        );
    }

    @Override
    public BotResponse handle(
            long userId,
            String data,
            UserSession session
    ) {

        if ("my_movies".equals(data)) {
            String text = collectionService.getUserMovies(userId);

            List<List<Button>> kb = List.of(
                    List.of(new Button(
                            "🗑 Удалить фильм",
                            "delete_movie_menu"
                    )),
                    List.of(new Button(
                            "🔗 Поделиться коллекцией",
                            "share_collection"
                    )),
                    List.of(new Button(
                            "⬅ Главное меню",
                            "main_menu"
                    ))
            );

            return BotResponse.photo(
                    "images/my_movies.jpg",
                    text,
                    kb
            );
        }

        if ("random_mine".equals(data)) {
            return BotResponse.photo(
                    "images/random_mine.jpg",
                    collectionService.getRandomFromUser(userId),
                    BotKeyboards.backWithAddKeyboard()
            );
        }

        if ("delete_movie_menu".equals(data)) {
            session.clearAll();

            List<Movie> userMovies =
                    collectionService.getUserMoviesList(userId);

            if (userMovies.isEmpty()) {
                return BotResponse.photo(
                        "images/delete_movie.jpg",
                        "Твоя подборка пуста, нечего удалять.",
                        BotKeyboards.backKeyboard()
                );
            }

            session.setState(UserSession.State.AWAITING_DELETE);

            return BotResponse.photo(
                    "images/delete_movie.jpg",
                    "🗑 <b>Выберите фильм, который хотите удалить:</b>",
                    deleteMovieKeyboard(userMovies)
            );
        }

        if (data.matches("delete_[1-9]\\d{0,8}")) {

            if (session.getState()
                    != UserSession.State.AWAITING_DELETE) {

                session.clearAll();

                return BotResponse.photo(
                        "images/action_cancelled.jpg",
                        "Сначала открой меню удаления фильмов.",
                        BotKeyboards.backKeyboard()
                );
            }

            int movieId = Integer.parseInt(
                    data.substring("delete_".length())
            );

            boolean movieBelongsToUser =
                    collectionService.getUserMoviesList(userId)
                            .stream()
                            .anyMatch(movie -> movie.getId() == movieId);

            if (!movieBelongsToUser) {
                session.clearAll();

                return BotResponse.photo(
                        "images/action_cancelled.jpg",
                        "Этот фильм отсутствует в твоей подборке. Обнови список фильмов.",
                        BotKeyboards.backKeyboard()
                );
            }

            String result =
                    collectionService.deleteFromUserCollection(
                            userId,
                            movieId
                    );

            session.clearAll();

            return BotResponse.photo(
                    "images/my_movies.jpg",
                    result,
                    BotKeyboards.backKeyboard()
            );
        }

        if ("share_collection".equals(data)) {

            List<Movie> movies =
                    collectionService.getUserMoviesList(userId);

            if (movies.isEmpty()) {
                return BotResponse.photo(
                        "images/my_movies.jpg",
                        "Твоя подборка пуста. Добавь фильмы, чтобы поделиться ею.",
                        BotKeyboards.backKeyboard()
                );
            }

            String token =
                    sharedCollectionService.createShareToken(userId);

            if (token == null) {
                return BotResponse.textOnly(
                        "Не удалось создать ссылку. Попробуй ещё раз."
                );
            }

            String link = "<a href=\"https://t.me/" + botUsername
                    + "?start=share_" + token
                    + "\">Открыть подборку в Telegram</a>";

            return BotResponse.photo(
                    "images/my_movies.jpg",
                    "🔗 <b>Ссылка на твою подборку готова!</b>\n\n"
                            + "Отправь её другу, чтобы он мог посмотреть твою коллекцию "
                            + "и добавить все фильмы к себе.\n\n"
                            + link,
                    List.of(
                            List.of(new Button(
                                    "❌ Отозвать ссылку",
                                    "revoke_share"
                            )),
                            List.of(new Button(
                                    "⬅ Главное меню",
                                    "main_menu"
                            ))
                    )
            );
        }

        if ("revoke_share".equals(data)) {

            boolean revoked =
                    sharedCollectionService.revokeShare(userId);

            String message = revoked
                    ? "Ссылка на твою подборку отозвана. Теперь она недействительна."
                    : "У тебя нет активной ссылки на подборку.";

            return BotResponse.photo(
                    "images/my_movies.jpg",
                    message,
                    BotKeyboards.backKeyboard()
            );
        }

        if (data.startsWith("import_shared_")) {

            String token =
                    data.substring("import_shared_".length());

            if (token.isBlank()) {
                return BotResponse.photo(
                        "images/welcome.jpg",
                        "Ссылка недействительна или была отозвана.",
                        BotKeyboards.mainMenu()
                );
            }

            ImportResult result =
                    sharedCollectionService.importSharedCollectionResult(
                            token,
                            userId
                    );

            if (result == null) {
                return BotResponse.photo(
                        "images/welcome.jpg",
                        "Не удалось импортировать подборку. Попробуй позже.",
                        BotKeyboards.mainMenu()
                );
            }

            switch (result) {

                case TOKEN_NOT_FOUND:
                    return BotResponse.photo(
                            "images/welcome.jpg",
                            "Ссылка недействительна или была отозвана.",
                            BotKeyboards.mainMenu()
                    );

                case OWN_COLLECTION:
                    return BotResponse.photo(
                            "images/welcome.jpg",
                            "Это твоя собственная подборка. Импортировать её нельзя.",
                            BotKeyboards.mainMenu()
                    );

                case NO_NEW_MOVIES:
                    return BotResponse.photo(
                            "images/welcome.jpg",
                            "В подборке нет новых для тебя фильмов. Возможно, ты уже добавил их все.",
                            BotKeyboards.mainMenu()
                    );

                case ERROR:
                    return BotResponse.photo(
                            "images/welcome.jpg",
                            "Не удалось импортировать подборку. Попробуй позже.",
                            BotKeyboards.mainMenu()
                    );

                case SUCCESS:
                    return BotResponse.photo(
                            "images/welcome.jpg",
                            "✅ Импорт завершён! Фильмы добавлены в твою подборку.",
                            BotKeyboards.mainMenu()
                    );

                default:
                    return BotResponse.photo(
                            "images/welcome.jpg",
                            "Не удалось импортировать подборку. Попробуй позже.",
                            BotKeyboards.mainMenu()
                    );
            }
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    private List<List<Button>> deleteMovieKeyboard(List<Movie> movies) {

        List<List<Button>> rows = new ArrayList<>();

        for (Movie movie : movies) {
            rows.add(List.of(
                    new Button(
                            "❌ " + movie.getTitle(),
                            "delete_" + movie.getId()
                    )
            ));
        }

        rows.add(List.of(
                new Button("⬅ Назад", "cancel_delete")
        ));

        return rows;
    }
}