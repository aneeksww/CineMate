package service;

import api.ExternalMovieApi;
import database.DB_connection;
import model.ApiMovie;
import model.Movie;
import repository.IMovieRepository;
import repository.SqliteMovieRepository;

import java.util.List;
import java.util.Map;

public class MovieService {

    private final IMovieRepository movieRepository;
    private final ExternalMovieApi externalMovieApi;

    public MovieService(IMovieRepository movieRepository, ExternalMovieApi externalMovieApi) {
        this.movieRepository = movieRepository;
        this.externalMovieApi = externalMovieApi;
    }

    public MovieService(DB_connection dbConnection, ExternalMovieApi externalMovieApi) {
        this(new SqliteMovieRepository(dbConnection, externalMovieApi), externalMovieApi);
    }

    public Map<Integer, String> getGenres() {
        return movieRepository.getGenres();
    }

    public boolean isPopularMoviesImportCompleted() {
        return movieRepository.isPopularMoviesImportCompleted();
    }

    public void markPopularMoviesImportCompleted() {
        movieRepository.markPopularMoviesImportCompleted();
    }

    public List<Movie> getTopMoviesByGenreList(int genreId) {
        return movieRepository.getTopMoviesByGenreList(genreId);
    }

    public Movie getRandomFromBaseMovie(int genreId) {
        return movieRepository.getRandomFromBaseMovie(genreId);
    }

    public String addMovie(long userId, int movieId) {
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

    public int saveMovie(ApiMovie apiMovie) {
        return movieRepository.saveMovie(apiMovie);
    }
}