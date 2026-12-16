package bot;

import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.DeleteMessage;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import data.UserData;
import model.Movie;
import model.ApiMovie;
import model.Review;
import service.CollectionService;
import service.MovieService;
import service.ReviewService;

public class CineMateBot implements LongPollingUpdateConsumer {

    private static final Logger log = LoggerFactory.getLogger(CineMateBot.class);

    private final TelegramClient telegramClient;
    private final UserData userData;
    private final MovieService movieService;
    private final CollectionService collectionService;
    private final ReviewService reviewService;

    // FSM
    private final Map<Long, String> userStates = new ConcurrentHashMap<>();
    private final Map<Long, Integer> tempMovieIds = new ConcurrentHashMap<>();
    private final Map<Long, Integer> tempRatings = new ConcurrentHashMap<>();
    private final Map<Long, ApiMovie> tempApiMovies = new ConcurrentHashMap<>();

    public CineMateBot(String token,
                       MovieService movieService,
                       CollectionService collectionService,
                       ReviewService reviewService) {
        this.telegramClient = new OkHttpTelegramClient(token);
        this.userData = new UserData();
        this.movieService = movieService;
        this.collectionService = collectionService;
        this.reviewService = reviewService;
    }

    @Override
    public void consume(List<Update> updates) {
        for (Update update : updates) {

            if (update.hasCallbackQuery()) {
                String data = update.getCallbackQuery().getData();
                long chatId = update.getCallbackQuery().getMessage().getChatId();
                int messageId = update.getCallbackQuery().getMessage().getMessageId();
                long userIdLong = update.getCallbackQuery().getFrom().getId();

                deleteMessage(chatId, messageId);

                if (data.equals("main_menu")) {
                    userStates.remove(userIdLong);
                    sendPhoto(chatId, "images/welcome.jpg", "🏠 <b>Главное меню</b>\n\nКуда отправимся?", mainMenu());
                    continue;
                }

                switch (data) {
                    case "add_movie" -> {
                        userStates.put(userIdLong, "AWAITING_TITLE");
                        sendPhoto(chatId, "images/add_movie.jpg", "📝 <b>Введите название фильма:</b>\n<i>(или /start для отмены)</i>", backWithAddKeyboard());
                    }
                    case "my_movies" -> {
                        String text = collectionService.getUserMovies(userIdLong);
                        InlineKeyboardMarkup kb = InlineKeyboardMarkup.builder()
                                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("🗑 Удалить фильм").callbackData("delete_movie_menu").build()))
                                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("⬅ Главное меню").callbackData("main_menu").build()))
                                .build();
                        sendPhoto(chatId, "images/my_movies.jpg", text, kb);
                    }
                    case "random_mine" -> sendPhoto(chatId, "images/random_mine.jpg", collectionService.getRandomFromUser(userIdLong), backWithAddKeyboard());
                    case "local_movies" -> {
                        Map<Integer, String> genres = movieService.getGenres();

                        if (genres.isEmpty()) {
                            sendPhoto(chatId, "images/base_movies.jpg",
                                    "В базе пока нет жанров.", backKeyboard());
                        } else {
                            sendPhoto(chatId, "images/base_movies.jpg",
                                    "🎬 <b>Выбери жанр:</b>", genreKeyboard(genres));
                        }
                    }
                    case "random_local" -> {
                        Map<Integer, String> genres = movieService.getGenres();

                        if (genres.isEmpty()) {
                            sendPhoto(chatId, "images/random_base.jpg",
                                    "В базе пока нет фильмов.", backKeyboard());
                        } else {
                            sendPhoto(chatId, "images/random_base.jpg",
                                    "🎲 <b>Выбери жанр для случайного фильма:</b>",
                                    genreKeyboardForRandom(genres));
                        }
                    }

                    case "cancel_add", "cancel_delete", "cancel_review" -> {
                        userStates.remove(userIdLong);
                        sendPhoto(chatId, "images/action_cancelled.jpg", "🚫 Действие отменено.", mainMenu());
                    }

                    case "my_reviews" -> {
                        String text = reviewService.getUserReviews(userIdLong);
                        InlineKeyboardMarkup kb = InlineKeyboardMarkup.builder()
                                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("➕ Написать отзыв").callbackData("write_review").build()))
                                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("🗑 Удалить отзыв").callbackData("delete_review_menu").build()))
                                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("⬅ Главное меню").callbackData("main_menu").build()))
                                .build();
                        sendPhoto(chatId, "images/reviews_list.jpg", text, kb);
                    }
                    case "write_review" -> {
                        List<Movie> movies = reviewService.getUserMoviesForReview(userIdLong);
                        if (movies.isEmpty()) {
                            sendPhoto(chatId, "images/choose_review_movie.jpg", "У тебя нет фильмов в подборке, нечего оценивать.", backKeyboard());
                        } else {
                            userStates.put(userIdLong, "AWAITING_REVIEW_MOVIE");
                            sendPhoto(chatId, "images/choose_review_movie.jpg", "🎬 Выберите фильм для отзыва:", reviewMovieKeyboard(movies));
                        }
                    }
                    case "delete_review_menu" -> {
                        List<Review> reviews = reviewService.getUserReviewsList(userIdLong);
                        if (reviews.isEmpty()) {
                            sendPhoto(chatId, "images/my_reviews.jpg", "У тебя нет отзывов, нечего удалять.", backKeyboard());
                        } else {
                            sendPhoto(chatId, "images/my_reviews.jpg", "🗑 <b>Выберите отзыв для удаления:</b>", deleteReviewKeyboard(reviews));
                        }
                    }
                    case "delete_movie_menu" -> {
                        List<Movie> userMovies = collectionService.getUserMoviesList(userIdLong);
                        if (userMovies.isEmpty()) {
                            sendPhoto(chatId, "images/delete_movie.jpg", "Твоя подборка пуста, нечего удалять.", backKeyboard());
                        } else {
                            userStates.put(userIdLong, "AWAITING_DELETE");
                            sendPhoto(chatId, "images/delete_movie.jpg", "🗑 <b>Выберите фильм, который хотите удалить:</b>", deleteMovieKeyboard(userIdLong));
                        }
                    }

                    case "help" -> sendPhoto(chatId, "images/help.jpg", getHelpText(), backKeyboard());

                    default -> {
                        if (data.equals("confirm_add_movie")) {
                            ApiMovie apiMovie = tempApiMovies.get(userIdLong);
                            if (apiMovie != null) {
                                int movieId = movieService.saveMovie(apiMovie);
                                if (movieId != -1) {
                                    String result = movieService.addMovie(userIdLong, apiMovie.getTitle(), movieId);
                                    userStates.remove(userIdLong);
                                    tempApiMovies.remove(userIdLong);
                                    sendPhoto(chatId, "images/welcome.jpg", result, mainMenu());
                                } else {
                                    sendMsg(chatId, "Не удалось сохранить фильм. Попробуй ещё раз.", backKeyboard());
                                }
                            }
                        } else if (data.startsWith("revmovie_")) {
                            int movieId = Integer.parseInt(data.substring("revmovie_".length()));
                            tempMovieIds.put(userIdLong, movieId);
                            userStates.put(userIdLong, "AWAITING_REVIEW_RATING");
                            sendPhoto(chatId, "images/rating.jpg", "⭐ Поставьте оценку фильму от 1 до 10:", ratingKeyboard());
                        } else if (data.startsWith("rating_")) {
                            int rating = Integer.parseInt(data.substring("rating_".length()));
                            tempRatings.put(userIdLong, rating);
                            userStates.put(userIdLong, "AWAITING_REVIEW_COMMENT");
                            sendPhoto(chatId, "images/write_review.jpg", "✍️ Напишите ваш комментарий к фильму:", backKeyboard());
                        } else if (data.startsWith("delreview_")) {
                            int reviewId = Integer.parseInt(data.substring("delreview_".length()));
                            String result = reviewService.deleteReview(userIdLong, reviewId);
                            sendPhoto(chatId, "images/reviews_list.jpg", result, backKeyboard());
                        } else if (data.startsWith("add_from_base_")) {
                            int movieId = Integer.parseInt(data.substring("add_from_base_".length()));
                            String result = movieService.addMovieById(userIdLong, movieId);
                            sendPhoto(chatId, "images/welcome.jpg", result, mainMenu());
                        } else if (data.startsWith("delete_")) {
                            int movieId = Integer.parseInt(data.substring("delete_".length()));
                            sendPhoto(chatId, "images/my_movies.jpg", collectionService.deleteFromUserCollection(userIdLong, movieId), backKeyboard());
                        } else if (data.startsWith("genre_")) {
                            int genreId = Integer.parseInt(data.substring("genre_".length()));
                            List<Movie> movies = movieService.getTopMoviesByGenreList(genreId);

                            if (movies.isEmpty()) {
                                sendPhoto(chatId, "images/base_movies.jpg",
                                        "В этом жанре пока нет фильмов.", backWithAddKeyboard());
                            } else {
                                StringBuilder sb = new StringBuilder("🏆 ТОП-10 ФИЛЬМОВ\n\n");
                                int position = 1;
                                for (Movie m : movies) {
                                    sb.append(position++).append(". ")
                                            .append(m.getTitle()).append(" — ⭐ ")
                                            .append(m.getRating()).append("\n");
                                }
                                sendPhoto(chatId, "images/base_movies.jpg",
                                        sb.toString(), baseMoviesKeyboard(movies));
                            }
                        } else if (data.startsWith("random_genre_")) {
                            int genreId = Integer.parseInt(data.substring("random_genre_".length()));
                            Movie movie = movieService.getRandomFromBaseMovie(genreId);

                            if (movie == null) {
                                sendPhoto(chatId, "images/random_base.jpg",
                                        "В этом жанре пока нет фильмов.", backWithAddKeyboard());
                            } else {
                                String text = "🎬 <b>" + movie.getTitle() + "</b>\n\n"
                                        + movie.getDesc() + "\n\n"
                                        + "⭐ IMDb: " + movie.getRating();
                                sendPhoto(chatId, "images/random_base.jpg", text, movieFromBaseKeyboard(movie));
                            }
                        }
                    }
                }
                continue;
            }

            if (update.hasMessage() && update.getMessage().hasText()) {
                String text = update.getMessage().getText();
                long chatId = update.getMessage().getChatId();
                long userIdLong = update.getMessage().getFrom().getId();

                if ("AWAITING_TITLE".equals(userStates.get(userIdLong))) {

                    if (text.startsWith("/")) {
                        userStates.remove(userIdLong);
                        sendPhoto(chatId, "images/action_cancelled.jpg",
                                "🚫 Добавление отменено.", mainMenu());
                        continue;
                    }

                    sendMsg(chatId, "🔎 Ищу фильм...", backWithAddKeyboard());

                    ApiMovie apiMovie = movieService.findMovieByTitle(text);

                    if (apiMovie == null) {
                        sendPhoto(chatId, "images/add_movie.jpg",
                                "😔 Фильм не найден или сервис временно недоступен. Попробуй другое название.",
                                backWithAddKeyboard());
                        continue;
                    }

                    tempApiMovies.put(userIdLong, apiMovie);
                    userStates.put(userIdLong, "AWAITING_MOVIE_CONFIRMATION");

                    String description = apiMovie.getDescription();

                    if (description == null || description.equals("N/A")) {
                        description = "Описание отсутствует.";
                    }

                    String result = "🎬 <b>" + apiMovie.getTitle() + "</b>\n\n"
                            + "📅 Год: " + apiMovie.getYear() + "\n"
                            + "⭐ IMDb: " + apiMovie.getRating() + "\n\n"
                            + description
                            + "\n\nДобавить этот фильм в свою подборку?";

                    sendPhoto(chatId, "images/add_movie.jpg",
                            result, confirmMovieKeyboard());

                    continue;
                }

                if ("AWAITING_REVIEW_COMMENT".equals(userStates.get(userIdLong))) {
                    int movieId = tempMovieIds.get(userIdLong);
                    int rating = tempRatings.get(userIdLong);
                    String result = reviewService.addReview(userIdLong, movieId, rating, text);

                    userStates.remove(userIdLong);
                    tempMovieIds.remove(userIdLong);
                    tempRatings.remove(userIdLong);

                    sendPhoto(chatId, "images/welcome.jpg", result, mainMenu());
                    continue;
                }

                if (text.equals("/start")) {
                    String helloText = "👋 <b>Привет!</b> Я — <b>CineMate</b>.\n\n" +
                            "Твой личный кино-помощник. Здесь ты можешь собирать фильмы в свою подборку, " +
                            "искать случайные картины и оставлять отзывы.\n\n" +
                            "👇 <i>Выбирай действие в меню ниже:</i>";
                    sendPhoto(chatId, "images/welcome.jpg", helloText, mainMenu());
                    userData.saveUser(userIdLong, update.getMessage().getFrom().getUserName());
                }

                if (text.equals("/help") || text.startsWith("/help@")) {
                    sendPhoto(chatId, "images/help.jpg", getHelpText(), backKeyboard());
                }
            }
        }
    }

    private void sendMsg(long chatId, String text, InlineKeyboardMarkup markup) {
        SendMessage msg = SendMessage.builder().chatId(chatId).text(text).parseMode("HTML").replyMarkup(markup).build();
        try {
            telegramClient.execute(msg);
        } catch (TelegramApiException e) {
            log.error("Ошибка отправки сообщения", e);
        }
    }

    private void sendPhoto(long chatId, String imagePath, String caption, InlineKeyboardMarkup markup) {
        InputStream is = getClass().getClassLoader().getResourceAsStream(imagePath);
        if (is == null) {
            sendMsg(chatId, caption, markup);
            return;
        }
        InputFile photo = new InputFile(is, imagePath);
        SendPhoto msg = SendPhoto.builder().chatId(chatId).photo(photo).caption(caption).parseMode("HTML").replyMarkup(markup).build();
        try {
            telegramClient.execute(msg);
        } catch (TelegramApiException e) {
            log.error("Ошибка отправки фото", e);
        }
    }

    private void deleteMessage(long chatId, int messageId) {
        try {
            telegramClient.execute(new DeleteMessage(String.valueOf(chatId), messageId));
        } catch (TelegramApiException e) {
            log.warn("Не удалось удалить сообщение {}", messageId, e);
        }
    }

    private InlineKeyboardMarkup mainMenu() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("➕ Добавить фильм").callbackData("add_movie").build()))
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder().text("📚 Моя подборка").callbackData("my_movies").build(),
                        InlineKeyboardButton.builder().text("🎲 Случайный из подборки").callbackData("random_mine").build()))
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder().text("🎬 База фильмов").callbackData("local_movies").build(),
                        InlineKeyboardButton.builder().text("🎰 Случайный из базы").callbackData("random_local").build()))
                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("✍️ Мои отзывы").callbackData("my_reviews").build()))
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder().text("❔ Справка").callbackData("help").build()))
                .build();
    }

    private InlineKeyboardMarkup confirmMovieKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder()
                                .text("✅ Добавить")
                                .callbackData("confirm_add_movie")
                                .build(),
                        InlineKeyboardButton.builder()
                                .text("❌ Отмена")
                                .callbackData("cancel_add")
                                .build()
                ))
                .build();
    }

    private InlineKeyboardMarkup genreKeyboard(Map<Integer, String> genres) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder =
                InlineKeyboardMarkup.builder();

        List<Map.Entry<Integer, String>> entries =
                new java.util.ArrayList<>(genres.entrySet());

        for (int i = 0; i < entries.size(); i += 2) {
            InlineKeyboardButton first = InlineKeyboardButton.builder()
                    .text(entries.get(i).getValue())
                    .callbackData("genre_" + entries.get(i).getKey())
                    .build();

            if (i + 1 < entries.size()) {
                InlineKeyboardButton second = InlineKeyboardButton.builder()
                        .text(entries.get(i + 1).getValue())
                        .callbackData("genre_" + entries.get(i + 1).getKey())
                        .build();

                builder.keyboardRow(new InlineKeyboardRow(first, second));
            } else {
                builder.keyboardRow(new InlineKeyboardRow(first));
            }
        }

        builder.keyboardRow(new InlineKeyboardRow(
                InlineKeyboardButton.builder()
                        .text("⬅ Главное меню")
                        .callbackData("main_menu")
                        .build()
        ));

        return builder.build();
    }

    private InlineKeyboardMarkup genreKeyboardForRandom(Map<Integer, String> genres) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder =
                InlineKeyboardMarkup.builder();

        List<Map.Entry<Integer, String>> entries =
                new java.util.ArrayList<>(genres.entrySet());

        for (int i = 0; i < entries.size(); i += 2) {
            InlineKeyboardButton first = InlineKeyboardButton.builder()
                    .text(entries.get(i).getValue())
                    .callbackData("random_genre_" + entries.get(i).getKey())
                    .build();

            if (i + 1 < entries.size()) {
                InlineKeyboardButton second = InlineKeyboardButton.builder()
                        .text(entries.get(i + 1).getValue())
                        .callbackData("random_genre_" + entries.get(i + 1).getKey())
                        .build();

                builder.keyboardRow(new InlineKeyboardRow(first, second));
            } else {
                builder.keyboardRow(new InlineKeyboardRow(first));
            }
        }

        builder.keyboardRow(new InlineKeyboardRow(
                InlineKeyboardButton.builder()
                        .text("⬅ Главное меню")
                        .callbackData("main_menu")
                        .build()
        ));

        return builder.build();
    }

    private InlineKeyboardMarkup baseMoviesKeyboard(List<Movie> movies) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder();
        for (Movie m : movies) {
            builder.keyboardRow(new InlineKeyboardRow(
                    InlineKeyboardButton.builder()
                            .text("➕ " + m.getTitle() + " — ⭐ " + m.getRating())
                            .callbackData("add_from_base_" + m.getId())
                            .build()
            ));
        }
        builder.keyboardRow(new InlineKeyboardRow(
                InlineKeyboardButton.builder().text("⬅ Назад").callbackData("local_movies").build()
        ));
        builder.keyboardRow(new InlineKeyboardRow(
                InlineKeyboardButton.builder().text("⬅ Главное меню").callbackData("main_menu").build()
        ));
        return builder.build();
    }

    private InlineKeyboardMarkup movieFromBaseKeyboard(Movie movie) {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder()
                                .text("➕ Добавить в подборку")
                                .callbackData("add_from_base_" + movie.getId())
                                .build()
                ))
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder()
                                .text("🎲 Ещё случайный")
                                .callbackData("random_local")
                                .build()
                ))
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder()
                                .text("⬅ Главное меню")
                                .callbackData("main_menu")
                                .build()
                ))
                .build();
    }

    private InlineKeyboardMarkup deleteMovieKeyboard(long userId) {
        List<Movie> movies = collectionService.getUserMoviesList(userId);
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder();
        for (Movie m : movies) {
            builder.keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("❌ " + m.getTitle()).callbackData("delete_" + m.getId()).build()));
        }
        builder.keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("⬅ Назад").callbackData("cancel_delete").build()));
        return builder.build();
    }

    private InlineKeyboardMarkup reviewMovieKeyboard(List<Movie> movies) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder();
        for (Movie m : movies) {
            builder.keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("🎬 " + m.getTitle()).callbackData("revmovie_" + m.getId()).build()));
        }
        builder.keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("⬅ Назад").callbackData("cancel_review").build()));
        return builder.build();
    }

    private InlineKeyboardMarkup deleteReviewKeyboard(List<Review> reviews) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder();
        for (Review r : reviews) {
            String label = "❌ " + r.getMovieTitle() + " — ⭐ " + r.getRating();
            builder.keyboardRow(new InlineKeyboardRow(
                    InlineKeyboardButton.builder()
                            .text(label)
                            .callbackData("delreview_" + r.getId())
                            .build()
            ));
        }
        builder.keyboardRow(new InlineKeyboardRow(
                InlineKeyboardButton.builder().text("⬅ Назад").callbackData("my_reviews").build()
        ));
        return builder.build();
    }

    private InlineKeyboardMarkup ratingKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("1").callbackData("rating_1").build(), InlineKeyboardButton.builder().text("2").callbackData("rating_2").build(), InlineKeyboardButton.builder().text("3").callbackData("rating_3").build(), InlineKeyboardButton.builder().text("4").callbackData("rating_4").build(), InlineKeyboardButton.builder().text("5").callbackData("rating_5").build()))
                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("6").callbackData("rating_6").build(), InlineKeyboardButton.builder().text("7").callbackData("rating_7").build(), InlineKeyboardButton.builder().text("8").callbackData("rating_8").build(), InlineKeyboardButton.builder().text("9").callbackData("rating_9").build(), InlineKeyboardButton.builder().text("10").callbackData("rating_10").build()))
                .keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("❌ Отмена").callbackData("cancel_review").build()))
                .build();
    }

    private InlineKeyboardMarkup backKeyboard() {
        return InlineKeyboardMarkup.builder().keyboardRow(new InlineKeyboardRow(InlineKeyboardButton.builder().text("⬅ Главное меню").callbackData("main_menu").build())).build();
    }

    private InlineKeyboardMarkup backWithAddKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder()
                                .text("➕ Добавить фильм")
                                .callbackData("add_movie")
                                .build()
                ))
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder()
                                .text("⬅ Главное меню")
                                .callbackData("main_menu")
                                .build()
                ))
                .build();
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