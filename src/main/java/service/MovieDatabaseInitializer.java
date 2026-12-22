package service;

import java.util.List;
import model.ApiMovie;
import repository.SaveMovieResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MovieDatabaseInitializer {

    private final MovieService movieService;

    private static final Logger logger =
            LoggerFactory.getLogger(MovieDatabaseInitializer.class);

    public MovieDatabaseInitializer(MovieService movieService) {
        this.movieService = movieService;
    }

    public void fillDatabase() {

        if (movieService.isPopularMoviesImportCompleted()) {
            logger.info("База фильмов уже заполнена. Импорт пропущен.");
            return;
        }

        int saved = 0;
        int notFound = 0;
        int errors = 0;

        for (String title : popularMovies) {

            logger.info("Ищу фильм: {}", title);

            MovieSearchResult result = movieService.searchMovieByTitle(title);

            if (result.getStatus() == MovieSearchStatus.NOT_FOUND) {
                logger.info("Не найден: {}", title);
                notFound++;
                continue;
            }

            if (result.getStatus() == MovieSearchStatus.ERROR) {
                logger.error("Ошибка запроса к OMDb для фильма: {}", title);
                errors++;
                continue;
            }

            ApiMovie apiMovie = result.getMovie();

            SaveMovieResult saveResult = movieService.saveMovie(apiMovie);

            if (saveResult.isSuccess()) {
                saved++;
                logger.info("Сохранён: {}", title);
            } else {
                errors++;
                logger.error("Ошибка сохранения: {}", title);
            }
        }

        if (errors == 0) {
            boolean marked = movieService.markPopularMoviesImportCompleted();

            if (marked) {
                logger.info("Импорт популярных фильмов завершён. Сохранено: {}, не найдено: {}",
                        saved, notFound);
            } else {
                logger.error("Фильмы сохранены, но не удалось записать статус завершения импорта.");
            }
        } else {
            logger.warn("При импорте возникли ошибки. При следующем запуске будет повторена попытка.");
        }

        logger.info("\nЗагрузка завершена!");
        logger.info("Успешно сохранено: {}", saved);
        logger.info("Не найдено: {}", notFound);
        logger.info("Ошибок: {}", errors);
    }

    private final List<String> popularMovies = List.of(
            // Драмы и классика
            "The Shawshank Redemption",
            "The Godfather",
            "The Godfather Part II",
            "12 Angry Men",
            "Schindler's List",
            "Forrest Gump",
            "The Green Mile",
            "One Flew Over the Cuckoo's Nest",
            "Good Will Hunting",
            "A Beautiful Mind",
            "The Pianist",
            "Dead Poets Society",
            "American Beauty",
            "The Pursuit of Happiness",
            "The Untouchables",

            // Криминал и триллеры
            "Pulp Fiction",
            "Fight Club",
            "Se7en",
            "The Silence of the Lambs",
            "Goodfellas",
            "The Departed",
            "Joker",
            "The Usual Suspects",
            "Prisoners",
            "Gone Girl",
            "Shutter Island",
            "No Country for Old Men",
            "Nightcrawler",
            "Zodiac",
            "The Wolf of Wall Street",

            // Фантастика
            "Interstellar",
            "Inception",
            "The Matrix",
            "Blade Runner 2049",
            "Blade Runner",
            "Arrival",
            "Dune",
            "Dune: Part Two",
            "The Martian",
            "2001: A Space Odyssey",
            "The Truman Show",
            "Eternal Sunshine of the Spotless Mind",
            "Everything Everywhere All at Once",
            "Back to the Future",
            "The Terminator",

            // Приключения и фэнтези
            "The Lord of the Rings: The Fellowship of the Ring",
            "The Lord of the Rings: The Two Towers",
            "The Lord of the Rings: The Return of the King",
            "Harry Potter and the Sorcerer's Stone",
            "Harry Potter and the Prisoner of Azkaban",
            "Pirates of the Caribbean: The Curse of the Black Pearl",
            "Gladiator",
            "Indiana Jones and the Last Crusade",
            "Jurassic Park",
            "Avatar",
            "Mad Max: Fury Road",
            "The Princess Bride",
            "Life of Pi",
            "The Revenant",

            // Ужасы
            "The Shining",
            "Get Out",
            "The Conjuring",
            "Hereditary",
            "A Quiet Place",
            "Alien",
            "The Thing",
            "Psycho",
            "The Exorcist",
            "Train to Busan",

            // Комедии и мелодрамы
            "The Grand Budapest Hotel",
            "Groundhog Day",
            "The Big Lebowski",
            "Home Alone",
            "The Mask",
            "Some Like It Hot",
            "Amelie",
            "La La Land",
            "The Notebook",
            "Before Sunrise",
            "500 Days of Summer",
            "Pretty Woman",
            "The Devil Wears Prada",
            "Little Miss Sunshine",
            "Knives Out",

            // Анимация
            "Spirited Away",
            "The Lion King",
            "WALL-E",
            "Coco",
            "Up",
            "Toy Story",
            "Ratatouille",
            "Inside Out",
            "Spider-Man: Into the Spider-Verse",
            "How to Train Your Dragon",

            // Военные и исторические
            "Saving Private Ryan",
            "1917",
            "Dunkirk",
            "The Imitation Game",
            "Braveheart"
    );
}