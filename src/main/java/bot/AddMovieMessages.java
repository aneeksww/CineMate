
package bot;

import repository.AddMovieResult;

public final class AddMovieMessages {

    private AddMovieMessages() {
    }

    public static String getMessage(AddMovieResult result) {
        if (result == null) {
            return "Не удалось добавить фильм. Попробуй ещё раз.";
        }

        return switch (result) {
            case ADDED -> "✅ Фильм добавлен в твою подборку!";
            case ALREADY_EXISTS -> "ℹ️ Этот фильм уже есть в твоей подборке.";
            case ERROR -> "Не удалось добавить фильм. Попробуй ещё раз.";
        };
    }
}
