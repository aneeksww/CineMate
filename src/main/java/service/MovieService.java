package service;

import api.ExternalMovieApi;
import model.ApiMovie;
import model.Movie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import repository.IMovieRepository;
import java.util.List;
import java.util.Map;

public class MovieService {

    private static final Logger log = LoggerFactory.getLogger(MovieService.class);

    private final IMovieRepository movieRepository;
    private final ExternalMovieApi externalMovieApi;

    public MovieService(IMovieRepository movieRepository, ExternalMovieApi externalMovieApi) {
        this.movieRepository = movieRepository;
        this.externalMovieApi = externalMovieApi;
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
        List<Movie> movies = getTopMoviesByGenreList(genreId);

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
        Movie movie = getRandomFromBaseMovie(genreId);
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
            log.error("Поиск фильма был прерван: {}", title, e);
            return null;
        } catch (java.io.IOException | IllegalStateException e) {
            log.error("Ошибка при поиске фильма по названию: {}", title, e);
            return null;
        }
    }

    public int saveMovie(ApiMovie apiMovie) {
        return movieRepository.saveMovie(apiMovie);
    }
}