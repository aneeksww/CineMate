package bot;

import model.Movie;
import service.MovieService;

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
        return "local_movies".equals(data)
                || "random_local".equals(data)
                || data.startsWith("genre_")
                || data.startsWith("random_genre_")
                || data.startsWith("add_from_base_");
    }

    @Override
    public BotResponse handle(long userId, String data, UserSession session) {
        if ("local_movies".equals(data)) {
            Map<Integer, String> genres = movieService.getGenres();
            if (genres.isEmpty()) {
                return BotResponse.photo("images/base_movies.jpg",
                        "В базе пока нет жанров.", backKeyboard());
            }
            return BotResponse.photo("images/base_movies.jpg",
                    "🎬 <b>Выбери жанр:</b>", genreKeyboard(genres));
        }

        if ("random_local".equals(data)) {
            Map<Integer, String> genres = movieService.getGenres();
            if (genres.isEmpty()) {
                return BotResponse.photo("images/random_base.jpg",
                        "В базе пока нет фильмов.", backKeyboard());
            }
            return BotResponse.photo("images/random_base.jpg",
                    "🎲 <b>Выбери жанр для случайного фильма:</b>",
                    genreKeyboardForRandom(genres));
        }

        if (data.startsWith("genre_")) {
            int genreId = Integer.parseInt(data.substring("genre_".length()));
            List<Movie> movies = movieService.getTopMoviesByGenreList(genreId);
            if (movies.isEmpty()) {
                return BotResponse.photo("images/base_movies.jpg",
                        "В этом жанре пока нет фильмов.", backWithAddKeyboard());
            }
            StringBuilder sb = new StringBuilder("🏆 ТОП-10 ФИЛЬМОВ\n\n");
            int position = 1;
            for (Movie m : movies) {
                sb.append(position++).append(". ")
                        .append(escapeHtml(m.getTitle())).append(" — ⭐ ")
                        .append(m.getRating()).append("\n");
            }
            return BotResponse.photo("images/base_movies.jpg", sb.toString(), baseMoviesKeyboard(movies));
        }

        if (data.startsWith("random_genre_")) {
            int genreId = Integer.parseInt(data.substring("random_genre_".length()));
            Movie movie = movieService.getRandomFromBaseMovie(genreId);
            if (movie == null) {
                return BotResponse.photo("images/random_base.jpg",
                        "В этом жанре пока нет фильмов.", backWithAddKeyboard());
            }
            String text = "🎬 <b>" + escapeHtml(movie.getTitle()) + "</b>\n\n"
                    + escapeHtml(movie.getDesc()) + "\n\n"
                    + "⭐ IMDb: " + movie.getRating();
            return BotResponse.photo("images/random_base.jpg", text, movieFromBaseKeyboard(movie));
        }

        if (data.startsWith("add_from_base_")) {
            int movieId = Integer.parseInt(data.substring("add_from_base_".length()));
            String result = movieService.addMovie(userId, movieId);
            return BotResponse.photo("images/welcome.jpg", result, mainMenu());
        }

        return BotResponse.textOnly("Неизвестная команда.");
    }

    private List<List<Button>> genreKeyboard(Map<Integer, String> genres) {
        List<List<Button>> rows = new ArrayList<>();
        List<Map.Entry<Integer, String>> entries = new ArrayList<>(genres.entrySet());
        for (int i = 0; i < entries.size(); i += 2) {
            List<Button> row = new ArrayList<>();
            row.add(new Button(entries.get(i).getValue(), "genre_" + entries.get(i).getKey()));
            if (i + 1 < entries.size()) {
                row.add(new Button(entries.get(i + 1).getValue(), "genre_" + entries.get(i + 1).getKey()));
            }
            rows.add(row);
        }
        rows.add(List.of(new Button("⬅ Главное меню", "main_menu")));
        return rows;
    }

    private List<List<Button>> genreKeyboardForRandom(Map<Integer, String> genres) {
        List<List<Button>> rows = new ArrayList<>();
        List<Map.Entry<Integer, String>> entries = new ArrayList<>(genres.entrySet());
        for (int i = 0; i < entries.size(); i += 2) {
            List<Button> row = new ArrayList<>();
            row.add(new Button(entries.get(i).getValue(), "random_genre_" + entries.get(i).getKey()));
            if (i + 1 < entries.size()) {
                row.add(new Button(entries.get(i + 1).getValue(), "random_genre_" + entries.get(i + 1).getKey()));
            }
            rows.add(row);
        }
        rows.add(List.of(new Button("⬅ Главное меню", "main_menu")));
        return rows;
    }

    private List<List<Button>> baseMoviesKeyboard(List<Movie> movies) {
        List<List<Button>> rows = new ArrayList<>();
        for (Movie m : movies) {
            rows.add(List.of(new Button("➕ " + escapeHtml(m.getTitle()) + " — ⭐ " + m.getRating(),
                    "add_from_base_" + m.getId())));
        }
        rows.add(List.of(new Button("⬅ Назад", "local_movies")));
        rows.add(List.of(new Button("⬅ Главное меню", "main_menu")));
        return rows;
    }

    private List<List<Button>> movieFromBaseKeyboard(Movie movie) {
        return List.of(
                List.of(new Button("➕ Добавить в подборку", "add_from_base_" + movie.getId())),
                List.of(new Button("🎲 Ещё случайный", "random_local")),
                List.of(new Button("⬅ Главное меню", "main_menu"))
        );
    }

    private List<List<Button>> backKeyboard() {
        return List.of(List.of(new Button("⬅ Главное меню", "main_menu")));
    }

    private List<List<Button>> backWithAddKeyboard() {
        return List.of(
                List.of(new Button("➕ Добавить фильм", "add_movie")),
                List.of(new Button("⬅ Главное меню", "main_menu"))
        );
    }

    private List<List<Button>> mainMenu() {
        return List.of(
                List.of(new Button("➕ Добавить фильм", "add_movie")),
                List.of(new Button("📚 Моя подборка", "my_movies"), new Button("🎲 Случайный из подборки", "random_mine")),
                List.of(new Button("🎬 База фильмов", "local_movies"), new Button("🎰 Случайный из базы", "random_local")),
                List.of(new Button("✍️ Мои отзывы", "my_reviews")),
                List.of(new Button("❔ Справка", "help"))
        );
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}