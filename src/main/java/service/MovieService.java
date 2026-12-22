package service;

import api.IMovieApi;
import database.DBConnection;
import model.ApiMovie;
import model.Movie;
import repository.AddMovieResult;
import repository.IMovieRepository;
import repository.SaveMovieResult;
import repository.SqliteMovieRepository;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class MovieService {

    private final IMovieRepository movieRepository;
    private final IMovieApi movieApi;

    public MovieService(
            IMovieRepository movieRepository,
            IMovieApi movieApi
    ) {
        this.movieRepository = movieRepository;
        this.movieApi = movieApi;
    }

    public MovieService(
            DBConnection dbConnection,
            IMovieApi movieApi
    ) {
        this(new SqliteMovieRepository(dbConnection), movieApi);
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

    public MovieSearchResult searchMovieByTitle(String title) {
        try {
            ApiMovie movie = movieApi.searchMovie(title);

            if (movie == null) {
                return new MovieSearchResult(
                        MovieSearchStatus.NOT_FOUND,
                        null
                );
            }

            return new MovieSearchResult(
                    MovieSearchStatus.FOUND,
                    movie
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            return new MovieSearchResult(
                    MovieSearchStatus.ERROR,
                    null
            );

        } catch (IOException | IllegalStateException e) {
            return new MovieSearchResult(
                    MovieSearchStatus.ERROR,
                    null
            );
        }
    }

    public SaveMovieResult saveMovie(ApiMovie apiMovie) {
        return movieRepository.saveMovie(apiMovie);
    }
}