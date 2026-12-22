package repository;

import model.ApiMovie;
import model.Movie;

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

    List<Movie> getUserMovies(long userId);

    Movie getRandomFromUser(long userId);

    boolean deleteFromUserCollection(long userId, int movieId);

}