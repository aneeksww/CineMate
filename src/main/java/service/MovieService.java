package service;

import api.ExternalMovieApi;
import database.DBConnection;
import model.ApiMovie;
import model.Movie;
import repository.IMovieRepository;
import repository.SqliteMovieRepository;
import repository.AddMovieResult;
import repository.SaveMovieResult;
import java.util.List;
import java.util.Map;



public class MovieService {

    private final IMovieRepository movieRepository;
    private final ExternalMovieApi externalMovieApi;

    public MovieService(IMovieRepository movieRepository, ExternalMovieApi externalMovieApi) {
        this.movieRepository = movieRepository;
        this.externalMovieApi = externalMovieApi;
    }

    public MovieService(DBConnection dbConnection, ExternalMovieApi externalMovieApi) {
        this(new SqliteMovieRepository(dbConnection), externalMovieApi);
    }

    public Map<Integer, String> getGenres() {
        return movieRepository.getGenres();
    }

    public boolean isPopularMoviesImportCompleted() {
        return movieRepository.isPopularMoviesImportCompleted();
    }

    public boolean markPopularMoviesImportCompleted() {
        return movieRepository.markPopularMoviesImportCompleted();
    }

    public List<Movie> getTopMoviesByGenreList(int genreId) {
        return movieRepository.getTopMoviesByGenreList(genreId);
    }

    public Movie getRandomFromBaseMovie(int genreId) {
        return movieRepository.getRandomFromBaseMovie(genreId);
    }

    public AddMovieResult addMovie(long userId, int movieId) {
        return movieRepository.addMovie(userId, movieId);
    }

    public ApiMovie findMovieByTitle(String title) {
        try {
            return externalMovieApi.searchMovie(title);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (java.io.IOException | IllegalStateException e) {
            return null;
        }
    }

    public MovieSearchResult searchMovieByTitle(String title) {
        try {
            ApiMovie movie = externalMovieApi.searchMovie(title);

            if (movie == null) {
                return new MovieSearchResult(MovieSearchStatus.NOT_FOUND, null);
            }

            return new MovieSearchResult(MovieSearchStatus.FOUND, movie);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new MovieSearchResult(MovieSearchStatus.ERROR, null);

        } catch (java.io.IOException | IllegalStateException e) {
            return new MovieSearchResult(MovieSearchStatus.ERROR, null);
        }
    }

    public SaveMovieResult saveMovie(ApiMovie apiMovie) {
        return movieRepository.saveMovie(apiMovie);
    }
}