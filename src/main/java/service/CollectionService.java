
package service;

import model.Movie;
import repository.IMovieRepository;
import util.HtmlUtils;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CollectionService {

    private static final Logger logger =
            LoggerFactory.getLogger(CollectionService.class);

    private final IMovieRepository movieRepository;

    public CollectionService(IMovieRepository movieRepository) {
        this.movieRepository = movieRepository;
    }

    public String getUserMovies(long userId) {
        List<Movie> movies = movieRepository.getUserMovies(userId);

        if (movies == null) {
            return "Подборка не найдена";
        }

        if (movies.isEmpty()) {
            return "В вашей подборке пока нет фильмов.";
        }

        StringBuilder sb = new StringBuilder("Ваша подборка:\n\n");

        for (Movie movie : movies) {
            sb.append("🎬 ")
                    .append(HtmlUtils.escape(movie.getTitle()))
                    .append(" — ⭐ ")
                    .append(movie.getRating())
                    .append("\n");
        }

        return sb.toString();
    }

    public String getRandomFromUser(long userId) {
        Movie movie = movieRepository.getRandomFromUser(userId);

        if (movie == null) {
            return "В вашей подборке нет фильмов.";
        }

        return "🎬 " + HtmlUtils.escape(movie.getTitle()) + "\n\n"
                + HtmlUtils.escape(movie.getDesc()) + "\n\n"
                + "⭐ IMDb: " + movie.getRating();
    }

    public String deleteFromUserCollection(long userId, int movieId) {
        boolean deleted =
                movieRepository.deleteFromUserCollection(userId, movieId);

        if (deleted) {
            return "Фильм удален из подборки.";
        }

        return "Фильм не найден в подборке.";
    }

    public List<Movie> getUserMoviesList(long userId) {
        return movieRepository.getUserMovies(userId);
    }
    public boolean userHasMovie(long userId, int movieId) {
        return movieRepository.userHasMovie(userId, movieId);
    }
}
