package repository;

import model.Movie;

import java.util.List;

public interface ISharedCollectionRepository {

    boolean saveShareToken(long ownerId, String token);

    boolean tokenExists(String token);

    List<Movie> getSharedMovies(String token);

    SharedCollectionImportStatus importSharedCollection(
            String token,
            long recipientId
    );

    boolean revokeShare(long ownerId);
}