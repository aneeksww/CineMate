package repository;

import model.ApiMovie;
import model.Movie;
import model.Review;

import java.util.List;
import java.util.Map;

public interface IMovieRepository {

    Map<Integer, String> getGenres();

    List<Movie> getTopMoviesByGenreList(int genreId);

    Movie getRandomFromBaseMovie(int genreId);

    AddMovieResult addMovie(long userId, int movieId);

    SaveMovieResult saveMovie(ApiMovie apiMovie);

    boolean isPopularMoviesImportCompleted();

    boolean markPopularMoviesImportCompleted();

    boolean userHasMovie(long userId, int movieId);

    List<Movie> getUserMovies(long userId);

    Movie getRandomFromUser(long userId);

    boolean deleteFromUserCollection(long userId, int movieId);

    // Работа с отзывами
    List<Review> getUserReviews(long userId);

    List<Movie> getUserMoviesForReview(long userId);

    boolean userOwnsReview(long userId, int reviewId);

    // 1 — удалён, 0 — не найден, -1 — ошибка
    int deleteReview(long userId, int reviewId);

    boolean addReview(long userId, int movieId, int rating, String comment);
}