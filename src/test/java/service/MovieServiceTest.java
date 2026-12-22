package service;

import api.ExternalMovieApi;
import model.ApiMovie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import repository.IMovieRepository;
import repository.AddMovieResult;
import repository.SaveMovieResult;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MovieServiceTest {

    @Mock
    private IMovieRepository mockRepository;

    @Mock
    private ExternalMovieApi mockExternalApi;

    private MovieService createService() {
        return new MovieService(mockRepository, mockExternalApi);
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
        MovieService service = createService();

        when(mockRepository.addMovie(42L, 7))
                .thenReturn(AddMovieResult.ADDED);

        AddMovieResult result = service.addMovie(42L, 7);

        assertEquals(AddMovieResult.ADDED, result);
        verify(mockRepository).addMovie(42L, 7);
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

    @Test
    void testGetTopMoviesByGenreList_DelegatesToRepository() {
        when(mockRepository.getTopMoviesByGenreList(4))
                .thenReturn(java.util.List.of(
                        new model.Movie(1, "Матрица", "Фантастика", "", "8.7"),
                        new model.Movie(2, "Начало", "Фантастика", "", "8.8")
                ));
        MovieService service = createService();

        var movies = service.getTopMoviesByGenreList(4);

        assertEquals(2, movies.size());
        assertEquals("Матрица", movies.get(0).getTitle());
        verify(mockRepository).getTopMoviesByGenreList(4);
    }

    @Test
    void testGetRandomFromBaseMovie_DelegatesToRepository() {
        when(mockRepository.getRandomFromBaseMovie(4))
                .thenReturn(new model.Movie(1, "Интерстеллар", "Фантастика", "Космос", "8.7"));
        MovieService service = createService();

        var movie = service.getRandomFromBaseMovie(4);

        assertNotNull(movie);
        assertEquals("Интерстеллар", movie.getTitle());
        verify(mockRepository).getRandomFromBaseMovie(4);
    }

    @Test
    void testSaveMovie_DelegatesToRepository() {
        ApiMovie apiMovie = new ApiMovie("tt1", "Matrix", "1999", "Action", "Neo", "8.7");
        SaveMovieResult expected = SaveMovieResult.success(10);

        when(mockRepository.saveMovie(apiMovie)).thenReturn(expected);
        MovieService service = createService();

        SaveMovieResult result = service.saveMovie(apiMovie);

        assertTrue(result.isSuccess());
        assertEquals(10, result.getMovieId());
        verify(mockRepository).saveMovie(apiMovie);
    }
    @Test
    void testIsPopularMoviesImportCompleted_DelegatesToRepository() {
        when(mockRepository.isPopularMoviesImportCompleted()).thenReturn(true);
        MovieService service = createService();

        assertTrue(service.isPopularMoviesImportCompleted());
        verify(mockRepository).isPopularMoviesImportCompleted();
    }

    @Test
    void testMarkPopularMoviesImportCompleted_DelegatesToRepository() {
        when(mockRepository.markPopularMoviesImportCompleted()).thenReturn(true);

        MovieService service = createService();

        boolean result = service.markPopularMoviesImportCompleted();

        assertTrue(result);
        verify(mockRepository).markPopularMoviesImportCompleted();
    }
}