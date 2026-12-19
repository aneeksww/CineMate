package service;

import api.ExternalMovieApi;
import model.ApiMovie;
import model.Movie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import repository.IMovieRepository;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MovieServiceTest {

    @Mock
    private IMovieRepository mockRepository;

    @Mock
    private ExternalMovieApi mockExternalApi;

    private MovieService createService() {
        return new MovieService(mockRepository, mockExternalApi);
    }

    @Test
    void testGetBaseMovies_DelegatesToRepository() {
        when(mockRepository.getBaseMovies()).thenReturn("Культовая база:\n\n• Матрица (Фантастика)");
        MovieService service = createService();

        String result = service.getBaseMovies();

        assertTrue(result.contains("Матрица"));
        verify(mockRepository).getBaseMovies();
    }

    @Test
    void testGetGenres_DelegatesToRepository() {
        when(mockRepository.getGenres()).thenReturn(Map.of(1, "Боевик"));
        MovieService service = createService();

        Map<Integer, String> genres = service.getGenres();

        assertEquals("Боевик", genres.get(1));
        verify(mockRepository).getGenres();
    }

    @Test
    void testAddMovie_DelegatesToRepository() {
        when(mockRepository.addMovie(42L, 7)).thenReturn("✅ Фильм добавлен в твою подборку!");
        MovieService service = createService();

        String result = service.addMovie(42L, 7);

        assertEquals("✅ Фильм добавлен в твою подборку!", result);
        verify(mockRepository).addMovie(42L, 7);
    }

    @Test
    void testGetTopMoviesByGenre_ReturnsNumberedList() {
        when(mockRepository.getTopMoviesByGenreList(4)).thenReturn(List.of(
                new Movie(1, "Матрица", "Фантастика", "", "8.7"),
                new Movie(2, "Начало", "Фантастика", "", "8.8")
        ));
        MovieService service = createService();

        String result = service.getTopMoviesByGenre(4);

        assertTrue(result.contains("1. Матрица — ⭐ 8.7"));
        assertTrue(result.contains("2. Начало — ⭐ 8.8"));
    }

    @Test
    void testGetTopMoviesByGenre_WhenEmpty_ReturnsEmptyMessage() {
        when(mockRepository.getTopMoviesByGenreList(99)).thenReturn(List.of());
        MovieService service = createService();

        String result = service.getTopMoviesByGenre(99);

        assertEquals("В этом жанре пока нет фильмов.", result);
    }

    @Test
    void testGetRandomFromBase_ReturnsMovieDescription() {
        when(mockRepository.getRandomFromBaseMovie(4)).thenReturn(
                new Movie(1, "Интерстеллар", "Фантастика", "Космос и любовь", "8.7"));
        MovieService service = createService();

        String result = service.getRandomFromBase(4);

        assertTrue(result.contains("Интерстеллар"));
        assertTrue(result.contains("Космос и любовь"));
        assertTrue(result.contains("⭐ IMDb: 8.7"));
    }

    @Test
    void testGetRandomFromBase_WhenEmpty_ReturnsEmptyMessage() {
        when(mockRepository.getRandomFromBaseMovie(4)).thenReturn(null);
        MovieService service = createService();

        String result = service.getRandomFromBase(4);

        assertEquals("В этом жанре пока нет фильмов.", result);
    }

    @Test
    void testFindMovieByTitle_DelegatesToApi() throws Exception {
        ApiMovie expected = new ApiMovie("tt0133093", "The Matrix", "1999",
                "Action, Sci-Fi", "Neo", "8.7");
        when(mockExternalApi.searchMovie("Matrix")).thenReturn(expected);
        MovieService service = createService();

        ApiMovie actual = service.findMovieByTitle("Matrix");

        assertSame(expected, actual);
        verify(mockExternalApi).searchMovie("Matrix");
    }

    @Test
    void testFindMovieByTitle_WhenApiThrows_ReturnsNull() throws Exception {
        when(mockExternalApi.searchMovie("Matrix")).thenThrow(new IllegalStateException("network"));
        MovieService service = createService();

        ApiMovie actual = service.findMovieByTitle("Matrix");

        assertNull(actual);
    }
}