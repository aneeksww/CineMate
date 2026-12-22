package service;

import database.DBConnection;
import model.Movie;
import repository.ISharedCollectionRepository;
import repository.SharedCollectionImportStatus;
import repository.SqliteSharedCollectionRepository;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public class SharedCollectionService {

    private final ISharedCollectionRepository sharedCollectionRepository;
    private final SecureRandom random = new SecureRandom();

    public SharedCollectionService(
            ISharedCollectionRepository sharedCollectionRepository
    ) {
        this.sharedCollectionRepository = sharedCollectionRepository;
    }

    // Совместимость с существующими тестами и старым способом создания сервиса.
    public SharedCollectionService(DBConnection dbConnection) {
        this(new SqliteSharedCollectionRepository(dbConnection));
    }

    // Создание или обновление ссылки на коллекцию.
    public String createShareToken(long ownerId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        boolean saved = sharedCollectionRepository.saveShareToken(
                ownerId,
                token
        );

        return saved ? token : null;
    }

    // Проверка существования токена.
    public boolean tokenExists(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }

        return sharedCollectionRepository.tokenExists(token);
    }

    // Получение фильмов владельца по токену.
    public List<Movie> getSharedMovies(String token) {
        if (token == null || token.isBlank()) {
            return new ArrayList<>();
        }

        return sharedCollectionRepository.getSharedMovies(token);
    }

    // Импорт всей чужой коллекции.
    public ImportResult importSharedCollectionResult(
            String token,
            long recipientId
    ) {
        if (token == null || token.isBlank()) {
            return ImportResult.TOKEN_NOT_FOUND;
        }

        SharedCollectionImportStatus status =
                sharedCollectionRepository.importSharedCollection(
                        token,
                        recipientId
                );

        return switch (status) {
            case SUCCESS -> ImportResult.SUCCESS;
            case NO_NEW_MOVIES -> ImportResult.NO_NEW_MOVIES;
            case TOKEN_NOT_FOUND -> ImportResult.TOKEN_NOT_FOUND;
            case OWN_COLLECTION -> ImportResult.OWN_COLLECTION;
            case ERROR -> ImportResult.ERROR;
        };
    }

    // Отзыв ссылки владельцем.
    public boolean revokeShare(long ownerId) {
        return sharedCollectionRepository.revokeShare(ownerId);
    }
}