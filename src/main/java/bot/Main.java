package bot;

import api.ExternalMovieApi;
import data.UserData;
import database.DB_connection;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.sql.Connection;
import java.sql.SQLException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import service.*;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws TelegramApiException, SQLException {

        String botToken = System.getenv("BOT_TOKEN");
        String omdbApiKey = System.getenv("OMDB_API_KEY");

        if (botToken == null || botToken.isBlank()) {
            throw new IllegalStateException("Не задана переменная окружения BOT_TOKEN.");
        }
        if (omdbApiKey == null || omdbApiKey.isBlank()) {
            throw new IllegalStateException("Не задана переменная окружения OMDB_API_KEY.");
        }

        DB_connection dbConnection = new DB_connection();
        dbConnection.initializeDatabase();
        log.info("db started");

        try (Connection connection = dbConnection.getConnection()) {
            log.info("db connection successful");
        } catch (SQLException e) {
            log.error("db not started", e);
            return;
        }

        MovieService movieService = new MovieService(dbConnection, new ExternalMovieApi());
        CollectionService collectionService = new CollectionService(dbConnection);
        ReviewService reviewService = new ReviewService(dbConnection);
        SharedCollectionService sharedCollectionService = new SharedCollectionService(dbConnection);

        UserData userData = new UserData(dbConnection);

        MovieDatabaseInitializer initializer = new MovieDatabaseInitializer(movieService);
        initializer.fillDatabase();

        TelegramBotsLongPollingApplication botsApplication = new TelegramBotsLongPollingApplication();

        CineMateBot bot = new CineMateBot(
                botToken, movieService, collectionService,
                reviewService, userData, sharedCollectionService
        );

        try {
            java.net.URL url = new java.net.URL("https://api.telegram.org");
            java.net.HttpURLConnection connection =
                    (java.net.HttpURLConnection) url.openConnection();

            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);

            System.out.println("Telegram API status: " + connection.getResponseCode());

        } catch (Exception e) {
            e.printStackTrace();
        }

        botsApplication.registerBot(botToken, bot);
        log.info("bot started");
    }
}