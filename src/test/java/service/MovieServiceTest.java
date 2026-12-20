
package service;

import api.ExternalMovieApi;
import model.ApiMovie;
import model.Movie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import repository.IMovieRepository;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MovieServiceTest {

    @Mock
    private IMovieRepository mockMovieRepository;

    @Mock
    private ExternalMovieApi mockExternalApi;

    private MovieService createService() {
        return new MovieService(mockMovieRepository, mockExternalApi);
    }

    // ---------- getBaseMovies ----------

    @Test
    void testGetBaseMovies_DelegatesToRepository() {
        MovieService service = createService();
        when(mockMovieRepository.getBaseMovies()).thenReturn("Культовая база:");

        String result = service.getBaseMovies();

        assertEquals("Культовая база:", result);
        verify(mockMovieRepository).getBaseMovies();
    }

    // ---------- getGenres ----------

    @Test
    void testGetGenres_DelegatesToRepository() {
        MovieService service = createService();
        Map<Integer, String> expected = Map.of(1, "Боевик", 2, "Комедия");
        when(mockMovieRepository.getGenres()).thenReturn(expected);

        Map<Integer, String> result = service.getGenres();

        assertEquals(expected, result);
        verify(mockMovieRepository).getGenres();
    }

    // ---------- addMovie ----------

    @Test
    void testAddMovie_DelegatesToRepository() {
        MovieService service = createService();
        when(mockMovieRepository.addMovie(42L, 7))
                .thenReturn("✅ Фильм добавлен в твою подборку!");

        String result = service.addMovie(42L, 7);

        assertEquals("✅ Фильм добавлен в твою подборку!", result);
        verify(mockMovieRepository).addMovie(42L, 7);
    }

    // ---------- getTopMoviesByGenre ----------

    @Test
    void testGetTopMoviesByGenre_ReturnsNumberedList() {
        MovieService service = createService();

        Movie first = mock(Movie.class);
        when(first.getTitle()).thenReturn("Матрица");
        when(first.getRating()).thenReturn("8.7");

        Movie second = mock(Movie.class);
        when(second.getTitle()).thenReturn("Начало");
        when(second.getRating()).thenReturn("8.8");

        when(mockMovieRepository.getTopMoviesByGenreList(4))
                .thenReturn(List.of(first, second));

        String result = service.getTopMoviesByGenre(4);

        assertTrue(result.contains("1. Матрица — ⭐ 8.7"));
        assertTrue(result.contains("2. Начало — ⭐ 8.8"));
        verify(mockMovieRepository).getTopMoviesByGenreList(4);
    }

    @Test
    void testGetTopMoviesByGenre_WhenEmpty_ReturnsEmptyMessage() {
        MovieService service = createService();
        when(mockMovieRepository.getTopMoviesByGenreList(99))
                .thenReturn(List.of());

        String result = service.getTopMoviesByGenre(99);

        assertEquals("В этом жанре пока нет фильмов.", result);
    }

    // ---------- getRandomFromBase ----------

    @Test
    void testGetRandomFromBase_ReturnsMovieDescription() {
        MovieService service = createService();

        Movie movie = mock(Movie.class);
        when(movie.getTitle()).thenReturn("Интерстеллар");
        when(movie.getDesc()).thenReturn("Космос и любовь");
        when(movie.getRating()).thenReturn("8.7");

        when(mockMovieRepository.getRandomFromBaseMovie(4))
                .thenReturn(movie);

        String result = service.getRandomFromBase(4);

        assertTrue(result.contains("Интерстеллар"));
        assertTrue(result.contains("Космос и любовь"));
        assertTrue(result.contains("⭐ IMDb: 8.7"));
        verify(mockMovieRepository).getRandomFromBaseMovie(4);
    }

    @Test
    void testGetRandomFromBase_WhenEmpty_ReturnsEmptyMessage() {
        MovieService service = createService();
        when(mockMovieRepository.getRandomFromBaseMovie(4))
                .thenReturn(null);

        String result = service.getRandomFromBase(4);

        assertEquals("В этом жанре пока нет фильмов.", result);
    }

    // ---------- findMovieByTitle ----------

    @Test
    void testFindMovieByTitle_DelegatesToApi() throws Exception {
        MovieService service = createService();
        ApiMovie expected = new ApiMovie(
                "tt0133093", "The Matrix", "1999",
                "Action, Sci-Fi", "Neo", "8.7"
        );

        when(mockExternalApi.searchMovie("Matrix")).thenReturn(expected);

        ApiMovie actual = service.findMovieByTitle("Matrix");

        assertSame(expected, actual);
        verify(mockExternalApi).searchMovie("Matrix");
    }

    @Test
    void testFindMovieByTitle_WhenApiThrows_ReturnsNull() throws Exception {
        MovieService service = createService();
        when(mockExternalApi.searchMovie("Matrix"))
                .thenThrow(new IOException("network"));

        ApiMovie actual = service.findMovieByTitle("Matrix");

        assertNull(actual);
    }

    @Test
    void testFindMovieByTitle_WhenInterrupted_ReturnsNullAndRestoresInterrupt()
            throws Exception {
        MovieService service = createService();
        when(mockExternalApi.searchMovie("Matrix"))
                .thenThrow(new InterruptedException("interrupted"));

        ApiMovie actual = service.findMovieByTitle("Matrix");

        assertNull(actual);
        assertTrue(Thread.currentThread().isInterrupted());

        // Сбрасываем флаг, чтобы он не влиял на следующие тесты.
        Thread.interrupted();
    }

    // ---------- saveMovie ----------

    @Test
    void testSaveMovie_DelegatesToRepository() {
        MovieService service = createService();
        ApiMovie apiMovie = new ApiMovie(
                "tt0133093", "The Matrix", "1999",
                "Action, Sci-Fi", "Neo", "8.7"
        );

        when(mockMovieRepository.saveMovie(apiMovie)).thenReturn(10);

        int result = service.saveMovie(apiMovie);

        assertEquals(10, result);
        verify(mockMovieRepository).saveMovie(apiMovie);
    }

    @Test
    void testSaveMovie_WithNullMovie_DelegatesToRepository() {
        MovieService service = createService();
        when(mockMovieRepository.saveMovie(null)).thenReturn(-1);

        int result = service.saveMovie(null);

        assertEquals(-1, result);
        verify(mockMovieRepository).saveMovie(null);
    }

    // ---------- import status ----------

    @Test
    void testIsBaseEmpty_DelegatesToRepository() {
        MovieService service = createService();
        when(mockMovieRepository.isBaseEmpty()).thenReturn(true);

        assertTrue(service.isBaseEmpty());
        verify(mockMovieRepository).isBaseEmpty();
    }

    @Test
    void testIsPopularMoviesImportCompleted_DelegatesToRepository() {
        MovieService service = createService();
        when(mockMovieRepository.isPopularMoviesImportCompleted())
                .thenReturn(true);

        assertTrue(service.isPopularMoviesImportCompleted());
        verify(mockMovieRepository).isPopularMoviesImportCompleted();
    }

    @Test
    void testMarkPopularMoviesImportCompleted_DelegatesToRepository() {
        MovieService service = createService();

        service.markPopularMoviesImportCompleted();

        verify(mockMovieRepository).markPopularMoviesImportCompleted();
    }
}
