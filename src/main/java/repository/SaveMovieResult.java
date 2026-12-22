package repository;

public class SaveMovieResult {

    private final boolean success;
    private final int movieId;

    private SaveMovieResult(boolean success, int movieId) {
        this.success = success;
        this.movieId = movieId;
    }

    public static SaveMovieResult success(int movieId) {
        if (movieId <= 0) {
            throw new IllegalArgumentException("ID фильма должен быть положительным");
        }
        return new SaveMovieResult(true, movieId);
    }

    public static SaveMovieResult error() {
        return new SaveMovieResult(false, 0);
    }

    public boolean isSuccess() {
        return success;
    }

    public int getMovieId() {
        if (!success) {
            throw new IllegalStateException("Фильм не был сохранён");
        }
        return movieId;
    }
}