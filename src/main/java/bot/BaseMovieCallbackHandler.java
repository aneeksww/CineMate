
package bot;

import model.Movie;
import service.MovieService;
import repository.AddMovieResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class BaseMovieCallbackHandler implements ICallbackHandler {

    private final MovieService movieService;

    public BaseMovieCallbackHandler(MovieService movieService) {
        this.movieService = movieService;
    }

    @Override
    public boolean canHandle(String data) {
        if (data == null) {
            return false;
        }

        return "local_movies".equals(data)
                || "random_local".equals(data)
                || data.matches("genre_[1-9]\\d{0,8}")
                || data.matches("random_genre_[1-9]\\d{0,8}")
                || data.matches("add_from_base_[1-9]\\d{0,8}");
    }

    @Override
    public BotResponse handle(long userId, String data, UserSession session) {
        if (!canHandle(data)) {
            return BotResponse.textOnly("Неизвестная команда.");
        }

        if ("local_movies".equals(data)) {
            Map<Integer, String> genres = movieService.getGenres();

            if (genres.isEmpty()) {
                return BotResponse.photo(
                        "images/base_movies.jpg",
                        "В базе пока нет жанров.",
                        BotKeyboards.backKeyboard()
                );
            }

            return BotResponse.photo(
                    "images/base_movies.jpg",
                    "🎬 <b>Выбери жанр:</b>",
                    genreKeyboard(genres, "genre_")
            );
        }

        if ("random_local".equals(data)) {
            Map<Integer, String> genres = movieService.getGenres();

            if (genres.isEmpty()) {
                return BotResponse.photo(
                        "images/random_base.jpg",
                        "В базе пока нет фильмов.",
                        BotKeyboards.backKeyboard()
                );
            }

            return BotResponse.photo(
                    "images/random_base.jpg",
                    "🎲 <b>Выбери жанр для случайного фильма:</b>",
                    genreKeyboard(genres, "random_genre_")
            );
        }

        if (data.startsWith("genre_")) {
            int genreId = Integer.parseInt(
                    data.substring("genre_".length())
            );

            List<Movie> movies = movieService.getTopMoviesByGenreList(genreId);

            if (movies.isEmpty()) {
                return BotResponse.photo(
                        "images/base_movies.jpg",
                        "В этом жанре пока нет фильмов.",
                        BotKeyboards.backWithAddKeyboard()
                );
            }

            StringBuilder sb = new StringBuilder("🏆 ТОП-10 ФИЛЬМОВ\n\n");
            int position = 1;

            for (Movie m : movies) {
                sb.append(position++)
                        .append(". ")
                        .append(HtmlUtils.escape(m.getTitle()))
                        .append(" — ⭐ ")
                        .append(m.getRating())
                        .append("\n");
            }

            return BotResponse.photo(
                    "images/base_movies.jpg",
                    sb.toString(),
                    baseMoviesKeyboard(movies)
            );
        }

        if (data.startsWith("random_genre_")) {
            int genreId = Integer.parseInt(
                    data.substring("random_genre_".length())
            );

            Movie movie = movieService.getRandomFromBaseMovie(genreId);

            if (movie == null) {
                return BotResponse.photo(
                        "images/random_base.jpg",
                        "В этом жанре пока нет фильмов.",
                        BotKeyboards.backWithAddKeyboard()
                );
            }

            String text = "🎬 <b>" + HtmlUtils.escape(movie.getTitle()) + "</b>\n\n"
                    + HtmlUtils.escape(movie.getDesc()) + "\n\n"
                    + "⭐ IMDb: " + movie.getRating();

            return BotResponse.photo(
                    "images/random_base.jpg",
                    text,
                    movieFromBaseKeyboard(movie)
            );
        }

        if (data.startsWith("add_from_base_")) {
            int movieId = Integer.parseInt(
                    data.substring("add_from_base_".length())
            );

            AddMovieResult result = movieService.addMovie(userId, movieId);

            String message = AddMovieMessages.getMessage(result);

            return BotResponse.photo(
                    "images/welcome.jpg",
                    message,
                    BotKeyboards.mainMenu()
            );
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    /**
     * Создаёт клавиатуру выбора жанра.
     * callbackPrefix определяет тип действия:
     * genre_ или random_genre_.
     */
    private List<List<Button>> genreKeyboard(
            Map<Integer, String> genres,
            String callbackPrefix
    ) {
        List<List<Button>> rows = new ArrayList<>();
        List<Map.Entry<Integer, String>> entries =
                new ArrayList<>(genres.entrySet());

        for (int i = 0; i < entries.size(); i += 2) {
            List<Button> row = new ArrayList<>();

            row.add(new Button(
                    entries.get(i).getValue(),
                    callbackPrefix + entries.get(i).getKey()
            ));

            if (i + 1 < entries.size()) {
                row.add(new Button(
                        entries.get(i + 1).getValue(),
                        callbackPrefix + entries.get(i + 1).getKey()
                ));
            }

            rows.add(row);
        }

        return BotKeyboards.withMainMenu(rows);
    }

    private List<List<Button>> baseMoviesKeyboard(List<Movie> movies) {
        List<List<Button>> rows = new ArrayList<>();

        for (Movie m : movies) {
            rows.add(List.of(
                    new Button(
                            "➕ " + m.getTitle() + " — ⭐ " + m.getRating(),
                            "add_from_base_" + m.getId()
                    )
            ));
        }

        rows.add(List.of(new Button("⬅ Назад", "local_movies")));

        return BotKeyboards.withMainMenu(rows);
    }

    private List<List<Button>> movieFromBaseKeyboard(Movie movie) {
        return BotKeyboards.withMainMenu(
                List.of(
                        List.of(new Button(
                                "➕ Добавить в подборку",
                                "add_from_base_" + movie.getId()
                        )),
                        List.of(new Button("🎲 Ещё случайный", "random_local"))
                )
        );
    }
}
