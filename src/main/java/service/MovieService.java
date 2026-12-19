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

    public MovieService() {
        this(new DB_connection(), new ExternalMovieApi());
    }

    public String startAddMovie(long userId) {
        return "Введите название фильма:";
    }

    public String getBaseMovies() {
        return movieRepository.getBaseMovies();
    }

    public Map<Integer, String> getGenres() {
        return movieRepository.getGenres();
    }

    public boolean isBaseEmpty() {
        return movieRepository.isBaseEmpty();
    }

    public boolean isPopularMoviesImportCompleted() {
        return movieRepository.isPopularMoviesImportCompleted();
    }

    public void markPopularMoviesImportCompleted() {
        movieRepository.markPopularMoviesImportCompleted();
    }

    public String getTopMoviesByGenre(int genreId) {
        List<Movie> movies = movieRepository.getTopMoviesByGenreList(genreId);

        if (movies.isEmpty()) {
            return "В этом жанре пока нет фильмов.";
        }

        StringBuilder sb = new StringBuilder("🏆 ТОП-10 ФИЛЬМОВ\n\n");
        int position = 1;
        for (Movie m : movies) {
            sb.append(position++).append(". ")
                    .append(m.getTitle()).append(" — ⭐ ")
                    .append(m.getRating()).append("\n");
        }
        return sb.toString();
    }

    public List<Movie> getTopMoviesByGenreList(int genreId) {
        return movieRepository.getTopMoviesByGenreList(genreId);
    }

    public String getRandomFromBase(int genreId) {
        Movie movie = movieRepository.getRandomFromBaseMovie(genreId);
        if (movie == null) {
            return "В этом жанре пока нет фильмов.";
        }
        return "🎬 <b>" + movie.getTitle() + "</b>\n\n"
                + movie.getDesc() + "\n\n"
                + "⭐ IMDb: " + movie.getRating();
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