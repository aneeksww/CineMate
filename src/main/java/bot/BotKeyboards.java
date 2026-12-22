package bot;

import java.util.List;

public final class BotKeyboards {

    private BotKeyboards() {
    }

    public static List<List<Button>> mainMenu() {
        return List.of(
                List.of(new Button("➕ Добавить фильм", "add_movie")),
                List.of(new Button("📚 Моя подборка", "my_movies"),
                        new Button("🎲 Случайный из подборки", "random_mine")),
                List.of(new Button("🎬 База фильмов", "local_movies"),
                        new Button("🎰 Случайный из базы", "random_local")),
                List.of(new Button("✍️ Мои отзывы", "my_reviews")),
                List.of(new Button("❔ Справка", "help"))
        );
    }

    public static List<List<Button>> backKeyboard() {
        return List.of(List.of(new Button("⬅ Главное меню", "main_menu")));
    }

    public static List<List<Button>> backWithAddKeyboard() {
        return List.of(
                List.of(new Button("➕ Добавить фильм", "add_movie")),
                List.of(new Button("⬅ Главное меню", "main_menu"))
        );
    }

    public static List<List<Button>> withMainMenu(
            List<List<Button>> rows
    ) {
        List<List<Button>> result = new java.util.ArrayList<>(rows);
        result.add(List.of(new Button("⬅ Главное меню", "main_menu")));
        return List.copyOf(result);
    }

}