package bot;

import api.ExternalMovieApi;
import data.UserData;
import database.DBConnection;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import repository.SqliteMovieRepository;
import repository.SqliteSharedCollectionRepository;
import repository.SqliteUserRepository;
import service.CollectionService;
import service.MovieDatabaseInitializer;
import service.MovieService;
import service.ReviewService;
import service.SharedCollectionService;

import java.sql.Connection;
import java.sql.SQLException;

public class Main {

    private static final Logger log =
            LoggerFactory.getLogger(Main.class);

    public static void main(String[] args)
            throws TelegramApiException, SQLException {

        String botToken = System.getenv("BOT_TOKEN");
        String omdbApiKey = System.getenv("OMDB_API_KEY");
        String botUsername = System.getenv("BOT_USERNAME");

        if (botToken == null || botToken.isBlank()) {
            throw new IllegalStateException(
                    "Не задана переменная окружения BOT_TOKEN."
            );
        }

        if (omdbApiKey == null || omdbApiKey.isBlank()) {
            throw new IllegalStateException(
                    "Не задана переменная окружения OMDB_API_KEY."
            );
        }

        if (botUsername == null || botUsername.isBlank()) {
            throw new IllegalStateException(
                    "Не задана переменная окружения BOT_USERNAME."
            );
        }

        DBConnection dbConnection = new DBConnection();
        dbConnection.initializeDatabase();
        log.info("db started");

        try (Connection connection = dbConnection.getConnection()) {
            log.info("db connection successful");
        } catch (SQLException e) {
            log.error("db not started", e);
            return;
        }

        ExternalMovieApi externalMovieApi =
                new ExternalMovieApi(omdbApiKey);

        SqliteMovieRepository movieRepository =
                new SqliteMovieRepository(dbConnection);

        SqliteUserRepository userRepository =
                new SqliteUserRepository(dbConnection);

        SqliteSharedCollectionRepository sharedCollectionRepository =
                new SqliteSharedCollectionRepository(dbConnection);

        MovieService movieService =
                new MovieService(movieRepository, externalMovieApi);

        CollectionService collectionService =
                new CollectionService(movieRepository);

        ReviewService reviewService =
                new ReviewService(movieRepository);

        SharedCollectionService sharedCollectionService =
                new SharedCollectionService(sharedCollectionRepository);

        UserData userData = new UserData(userRepository);

        MovieDatabaseInitializer initializer =
                new MovieDatabaseInitializer(movieService);

        initializer.fillDatabase();

        TelegramBotsLongPollingApplication botsApplication =
                new TelegramBotsLongPollingApplication();

        CineMateBot bot = new CineMateBot(
                botToken,
                movieService,
                collectionService,
                reviewService,
                userData,
                sharedCollectionService,
                botUsername
        );

        botsApplication.registerBot(botToken, bot);
        log.info("bot started");
    }
}