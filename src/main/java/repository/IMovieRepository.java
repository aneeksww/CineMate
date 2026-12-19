package repository;

import model.ApiMovie;
import model.Movie;

import java.util.List;
import java.util.Map;

public interface IMovieRepository {

    Map<Integer, String> getGenres();

    List<Movie> getTopMoviesByGenreList(int genreId);

    Movie getRandomFromBaseMovie(int genreId);

    String addMovie(long userId, int movieId);

    int saveMovie(ApiMovie apiMovie);

    boolean isPopularMoviesImportCompleted();

    void markPopularMoviesImportCompleted();

    String getBaseMovies();

    boolean isBaseEmpty();
}