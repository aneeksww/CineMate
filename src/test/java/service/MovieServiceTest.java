package service;

import api.ExternalMovieApi;
import model.ApiMovie;
import model.Movie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import repository.IMovieRepository;
import repository.AddMovieResult;
import repository.SaveMovieResult;

import java.io.IOException;
import java.util.List;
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
    void testSearchMovieByTitleWhenIOExceptionReturnsError() throws Exception {
        when(mockExternalApi.searchMovie("Matrix"))
                .thenThrow(new IOException("Network error"));

        MovieService service = createService();

        MovieSearchResult result = service.searchMovieByTitle("Matrix");

        assertEquals(MovieSearchStatus.ERROR, result.getStatus());
        assertNull(result.getMovie());
    }

    @Test
    void testGetGenresReturnsRepositoryGenres() {
        when(mockRepository.getGenres()).thenReturn(Map.of(1, "Боевик"));

        MovieService service = createService();

        Map<Integer, String> genres = service.getGenres();

        assertEquals(1, genres.size());
        assertEquals("Боевик", genres.get(1));
        verify(mockRepository).getGenres();
    }

    @Test
    void testAddMovieReturnsAddedResult() {
        when(mockRepository.addMovie(42L, 7))
                .thenReturn(AddMovieResult.ADDED);

        MovieService service = createService();

        AddMovieResult result = service.addMovie(42L, 7);

        assertEquals(AddMovieResult.ADDED, result);
        verify(mockRepository).addMovie(42L, 7);
    }

    @Test
    void testFindMovieByTitleReturnsMovie() throws Exception {
        ApiMovie expected = new ApiMovie(
                "tt0133093", "The Matrix", "1999",
                "Action, Sci-Fi", "Neo", "8.7"
        );

        when(mockExternalApi.searchMovie("Matrix")).thenReturn(expected);

        MovieService service = createService();

        ApiMovie actual = service.findMovieByTitle("Matrix");

        assertSame(expected, actual);
        verify(mockExternalApi).searchMovie("Matrix");
    }

    @Test
    void testFindMovieByTitleWhenMovieNotFoundReturnsNull() throws Exception {
        when(mockExternalApi.searchMovie("Unknown")).thenReturn(null);

        MovieService service = createService();

        ApiMovie actual = service.findMovieByTitle("Unknown");

        assertNull(actual);
    }

    @Test
    void testFindMovieByTitleWhenApiThrowsReturnsNull() throws Exception {
        when(mockExternalApi.searchMovie("Matrix"))
                .thenThrow(new IllegalStateException("API error"));

        MovieService service = createService();

        assertNull(service.findMovieByTitle("Matrix"));
    }

    @Test
    void testFindMovieByTitleWhenIOExceptionReturnsNull() throws Exception {
        when(mockExternalApi.searchMovie("Matrix"))
                .thenThrow(new IOException("Network error"));

        MovieService service = createService();

        assertNull(service.findMovieByTitle("Matrix"));
    }

    @Test
    void testFindMovieByTitleWhenInterruptedRestoresInterruptFlag() throws Exception {
        when(mockExternalApi.searchMovie("Matrix"))
                .thenThrow(new InterruptedException());

        MovieService service = createService();

        try {
            assertNull(service.findMovieByTitle("Matrix"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void testSearchMovieByTitleReturnsFoundResult() throws Exception {
        ApiMovie expected = new ApiMovie(
                "tt0133093", "The Matrix", "1999",
                "Action, Sci-Fi", "Neo", "8.7"
        );

        when(mockExternalApi.searchMovie("Matrix")).thenReturn(expected);

        MovieService service = createService();

        MovieSearchResult result = service.searchMovieByTitle("Matrix");

        assertEquals(MovieSearchStatus.FOUND, result.getStatus());
        assertSame(expected, result.getMovie());
    }

    @Test
    void testSearchMovieByTitleWhenNotFoundReturnsNotFound() throws Exception {
        when(mockExternalApi.searchMovie("Unknown")).thenReturn(null);

        MovieService service = createService();

        MovieSearchResult result = service.searchMovieByTitle("Unknown");

        assertEquals(MovieSearchStatus.NOT_FOUND, result.getStatus());
        assertNull(result.getMovie());
    }

    @Test
    void testSearchMovieByTitleWhenApiThrowsReturnsError() throws Exception {
        when(mockExternalApi.searchMovie("Matrix"))
                .thenThrow(new IllegalStateException("API error"));

        MovieService service = createService();

        MovieSearchResult result = service.searchMovieByTitle("Matrix");

        assertEquals(MovieSearchStatus.ERROR, result.getStatus());
        assertNull(result.getMovie());
    }

    @Test
    void testSearchMovieByTitleWhenInterruptedReturnsErrorAndRestoresFlag()
            throws Exception {

        when(mockExternalApi.searchMovie("Matrix"))
                .thenThrow(new InterruptedException());

        MovieService service = createService();

        try {
            MovieSearchResult result = service.searchMovieByTitle("Matrix");

            assertEquals(MovieSearchStatus.ERROR, result.getStatus());
            assertNull(result.getMovie());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void testGetTopMoviesByGenreListReturnsMovies() {
        List<Movie> expected = List.of(
                new Movie(1, "Матрица", "Фантастика", "", "8.7"),
                new Movie(2, "Начало", "Фантастика", "", "8.8")
        );

        when(mockRepository.getTopMoviesByGenreList(4)).thenReturn(expected);

        MovieService service = createService();

        List<Movie> actual = service.getTopMoviesByGenreList(4);

        assertEquals(2, actual.size());
        assertEquals("Матрица", actual.get(0).getTitle());
        assertEquals("Начало", actual.get(1).getTitle());
        verify(mockRepository).getTopMoviesByGenreList(4);
    }

    @Test
    void testGetRandomFromBaseMovieReturnsMovie() {
        Movie expected = new Movie(
                1, "Интерстеллар", "Фантастика", "Космос", "8.7"
        );

        when(mockRepository.getRandomFromBaseMovie(4)).thenReturn(expected);

        MovieService service = createService();

        Movie actual = service.getRandomFromBaseMovie(4);

        assertNotNull(actual);
        assertEquals("Интерстеллар", actual.getTitle());
        verify(mockRepository).getRandomFromBaseMovie(4);
    }

    @Test
    void testGetRandomFromBaseMovieWhenNoMovieReturnsNull() {
        when(mockRepository.getRandomFromBaseMovie(4)).thenReturn(null);

        MovieService service = createService();

        assertNull(service.getRandomFromBaseMovie(4));
    }

    @Test
    void testSaveMovieReturnsSuccessResult() {
        ApiMovie apiMovie = new ApiMovie(
                "tt1", "Matrix", "1999", "Action", "Neo", "8.7"
        );

        SaveMovieResult expected = SaveMovieResult.success(10);

        when(mockRepository.saveMovie(apiMovie)).thenReturn(expected);

        MovieService service = createService();

        SaveMovieResult result = service.saveMovie(apiMovie);

        assertTrue(result.isSuccess());
        assertEquals(10, result.getMovieId());
        verify(mockRepository).saveMovie(apiMovie);
    }

    @Test
    void testSaveMovieReturnsRepositoryError() {
        ApiMovie apiMovie = new ApiMovie(
                "tt1", "Matrix", "1999", "Action", "Neo", "8.7"
        );

        SaveMovieResult expected = SaveMovieResult.error();

        when(mockRepository.saveMovie(apiMovie)).thenReturn(expected);

        MovieService service = createService();

        SaveMovieResult result = service.saveMovie(apiMovie);

        assertFalse(result.isSuccess());
        verify(mockRepository).saveMovie(apiMovie);
    }

    @Test
    void testIsPopularMoviesImportCompletedReturnsTrue() {
        when(mockRepository.isPopularMoviesImportCompleted()).thenReturn(true);

        MovieService service = createService();

        assertTrue(service.isPopularMoviesImportCompleted());
    }

    @Test
    void testIsPopularMoviesImportCompletedReturnsFalse() {
        when(mockRepository.isPopularMoviesImportCompleted()).thenReturn(false);

        MovieService service = createService();

        assertFalse(service.isPopularMoviesImportCompleted());
    }

    @Test
    void testMarkPopularMoviesImportCompletedReturnsTrue() {
        when(mockRepository.markPopularMoviesImportCompleted()).thenReturn(true);

        MovieService service = createService();

        assertTrue(service.markPopularMoviesImportCompleted());
    }

    @Test
    void testMarkPopularMoviesImportCompletedReturnsFalse() {
        when(mockRepository.markPopularMoviesImportCompleted()).thenReturn(false);

        MovieService service = createService();

        assertFalse(service.markPopularMoviesImportCompleted());
    }
}
