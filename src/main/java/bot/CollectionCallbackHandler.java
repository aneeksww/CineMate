package bot;

import model.Movie;
import service.CollectionService;
import service.SharedCollectionService;

import java.util.ArrayList;
import java.util.List;

public class CollectionCallbackHandler implements ICallbackHandler {

    private static final String BOT_USERNAME = "cinemate_moviebot";

    private final CollectionService collectionService;
    private final SharedCollectionService sharedCollectionService;

    public CollectionCallbackHandler(CollectionService collectionService,
                                     SharedCollectionService sharedCollectionService) {
        this.collectionService = collectionService;
        this.sharedCollectionService = sharedCollectionService;
    }

    @Override
    public boolean canHandle(String data) {
        return "my_movies".equals(data)
                || "random_mine".equals(data)
                || "delete_movie_menu".equals(data)
                || data.startsWith("delete_")
                || "share_collection".equals(data)
                || "revoke_share".equals(data)
                || data.startsWith("import_shared_");
    }

    @Override
    public BotResponse handle(long userId, String data, UserSession session) {
        if ("my_movies".equals(data)) {
            String text = collectionService.getUserMovies(userId);
            List<List<Button>> kb = List.of(
                    List.of(new Button("🗑 Удалить фильм", "delete_movie_menu")),
                    List.of(new Button("🔗 Поделиться коллекцией", "share_collection")),
                    List.of(new Button("⬅ Главное меню", "main_menu"))
            );
            return BotResponse.photo("images/my_movies.jpg", text, kb);
        }

        if ("random_mine".equals(data)) {
            return BotResponse.photo("images/random_mine.jpg",
                    collectionService.getRandomFromUser(userId), backWithAddKeyboard());
        }

        if ("delete_movie_menu".equals(data)) {
            List<Movie> userMovies = collectionService.getUserMoviesList(userId);
            if (userMovies.isEmpty()) {
                return BotResponse.photo("images/delete_movie.jpg",
                        "Твоя подборка пуста, нечего удалять.", backKeyboard());
            }
            session.setState(UserSession.State.AWAITING_DELETE);
            return BotResponse.photo("images/delete_movie.jpg",
                    "🗑 <b>Выберите фильм, который хотите удалить:</b>", deleteMovieKeyboard(userId));
        }

        if (data.startsWith("delete_")) {
            int movieId = Integer.parseInt(data.substring("delete_".length()));
            return BotResponse.photo("images/my_movies.jpg",
                    collectionService.deleteFromUserCollection(userId, movieId), backKeyboard());
        }

        if ("share_collection".equals(data)) {
            List<Movie> movies = collectionService.getUserMoviesList(userId);

            if (movies.isEmpty()) {
                return BotResponse.photo("images/my_movies.jpg",
                        "Твоя подборка пуста. Добавь фильмы, чтобы поделиться ею.",
                        backKeyboard());
            }

            String token = sharedCollectionService.createShareToken(userId);

            if (token == null) {
                return BotResponse.textOnly("Не удалось создать ссылку. Попробуй ещё раз.");
            }

            String link = "https://t.me/" + BOT_USERNAME + "?start=share_" + token;

            return BotResponse.photo("images/my_movies.jpg",
                    "🔗 <b>Ссылка на твою подборку готова!</b>\n\n" +
                            "Отправь её другу, чтобы он мог посмотреть твою коллекцию " +
                            "и добавить все фильмы к себе.\n\n" +
                            link,
                    List.of(
                            List.of(new Button("❌ Отозвать ссылку", "revoke_share")),
                            List.of(new Button("⬅ Главное меню", "main_menu"))
                    ));
        }

        if ("revoke_share".equals(data)) {
            boolean revoked = sharedCollectionService.revokeShare(userId);
            String message = revoked
                    ? "Ссылка на твою подборку отозвана. Теперь она недействительна."
                    : "У тебя нет активной ссылки на подборку.";
            return BotResponse.photo("images/my_movies.jpg", message, backKeyboard());
        }

        if (data.startsWith("import_shared_")) {
            String token = data.substring("import_shared_".length());
            int imported = sharedCollectionService.importSharedCollection(token, userId);

            if (imported == -1) {
                return BotResponse.photo("images/welcome.jpg",
                        "Не удалось импортировать подборку. Возможно, ссылка больше не действует.",
                        mainMenu());
            }
            if (imported == -2) {
                return BotResponse.photo("images/welcome.jpg",
                        "Это твоя собственная подборка. Импортировать её нельзя.", mainMenu());
            }
            return BotResponse.photo("images/welcome.jpg",
                    "✅ Импорт завершён!\n\n" + "Добавлено новых фильмов: " + imported, mainMenu());
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    private List<List<Button>> deleteMovieKeyboard(long userId) {
        List<Movie> movies = collectionService.getUserMoviesList(userId);
        List<List<Button>> rows = new ArrayList<>();
        for (Movie m : movies) {
            rows.add(List.of(new Button("❌ " + escapeHtml(m.getTitle()), "delete_" + m.getId())));
        }
        rows.add(List.of(new Button("⬅ Назад", "cancel_delete")));
        return rows;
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

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}