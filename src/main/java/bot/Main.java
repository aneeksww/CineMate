package bot;

import database.DB_connection;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.sql.Connection;
import java.sql.SQLException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import service.MovieDatabaseInitializer;
import service.MovieService;
import service.CollectionService;
import service.ReviewService;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws TelegramApiException, SQLException {

        String botToken = System.getenv("BOT_TOKEN");
        String omdbApiKey = System.getenv("OMDB_API_KEY");

        if (botToken == null || botToken.isBlank()) {
            throw new IllegalStateException(
                    "Не задана переменная окружения BOT_TOKEN. "
                            + "Укажите токен Telegram-бота."
            );
        }

        if (omdbApiKey == null || omdbApiKey.isBlank()) {
            throw new IllegalStateException(
                    "Не задана переменная окружения OMDB_API_KEY. "
                            + "Укажите ключ доступа к OMDb API."
            );
        }

        DB_connection.initializeDatabase();
        log.info("db started");

        try (Connection connection = DB_connection.getConnection()) {
            log.info("db connection successful");
        } catch (SQLException e) {
            log.error("db not started", e);
            return;
        }

        MovieService movieService = new MovieService();
        CollectionService collectionService = new CollectionService();
        ReviewService reviewService = new ReviewService();

        MovieDatabaseInitializer initializer =
                new MovieDatabaseInitializer(movieService);

        initializer.fillDatabase();

        TelegramBotsLongPollingApplication botsApplication =
                new TelegramBotsLongPollingApplication();

        CineMateBot bot = new CineMateBot(
                botToken, movieService, collectionService, reviewService
        );

        botsApplication.registerBot(botToken, bot);

        log.info("bot started");

        System.out.println(movieService.getTopMoviesByGenre(4));
    }
}