package service;

import api.IMovieApi;
import model.ApiMovie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import repository.AddMovieResult;
import repository.IMovieRepository;
import repository.SaveMovieResult;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MovieServiceTest {

    @Mock
    private IMovieRepository mockRepository;

    @Mock
    private IMovieApi mockMovieApi;

    private MovieService createService() {
        return new MovieService(mockRepository, mockMovieApi);
    }

    @Test
    void searchMovieByTitleWhenMovieFoundReturnsFoundResult()
            throws Exception {

        ApiMovie expected = new ApiMovie(
                "tt0133093",
                "The Matrix",
                "1999",
                "Action, Sci-Fi",
                "Neo",
                "8.7"
        );

        when(mockMovieApi.searchMovie("Matrix"))
                .thenReturn(expected);

        MovieSearchResult result =
                createService().searchMovieByTitle("Matrix");

        assertEquals(MovieSearchStatus.FOUND, result.getStatus());
        assertSame(expected, result.getMovie());

        verify(mockMovieApi).searchMovie("Matrix");
    }

    @Test
    void searchMovieByTitleWhenMovieNotFoundReturnsNotFoundResult()
            throws Exception {

        when(mockMovieApi.searchMovie("Unknown"))
                .thenReturn(null);

        MovieSearchResult result =
                createService().searchMovieByTitle("Unknown");

        assertEquals(MovieSearchStatus.NOT_FOUND, result.getStatus());
        assertNull(result.getMovie());

        verify(mockMovieApi).searchMovie("Unknown");
    }

    @Test
    void searchMovieByTitleWhenIOExceptionReturnsErrorResult()
            throws Exception {

        when(mockMovieApi.searchMovie("Matrix"))
                .thenThrow(new IOException("Network error"));

        MovieSearchResult result =
                createService().searchMovieByTitle("Matrix");

        assertEquals(MovieSearchStatus.ERROR, result.getStatus());
        assertNull(result.getMovie());

        verify(mockMovieApi).searchMovie("Matrix");
    }

    @Test
    void searchMovieByTitleWhenIllegalStateExceptionReturnsErrorResult()
            throws Exception {

        when(mockMovieApi.searchMovie("Matrix"))
                .thenThrow(new IllegalStateException("API error"));

        MovieSearchResult result =
                createService().searchMovieByTitle("Matrix");

        assertEquals(MovieSearchStatus.ERROR, result.getStatus());
        assertNull(result.getMovie());

        verify(mockMovieApi).searchMovie("Matrix");
    }

    @Test
    void searchMovieByTitleWhenInterruptedReturnsErrorAndRestoresInterruptFlag()
            throws Exception {

        when(mockMovieApi.searchMovie("Matrix"))
                .thenThrow(new InterruptedException());

        try {
            MovieSearchResult result =
                    createService().searchMovieByTitle("Matrix");

            assertEquals(MovieSearchStatus.ERROR, result.getStatus());
            assertNull(result.getMovie());
            assertTrue(Thread.currentThread().isInterrupted());

        } finally {
            // Не оставляем interrupt-флаг для других тестов.
            Thread.interrupted();
        }

        verify(mockMovieApi).searchMovie("Matrix");
    }

    @Test
    void addMovieReturnsRepositoryResult() {
        when(mockRepository.addMovie(42L, 7))
                .thenReturn(AddMovieResult.ADDED);

        AddMovieResult result =
                createService().addMovie(42L, 7);

        assertEquals(AddMovieResult.ADDED, result);

        verify(mockRepository).addMovie(42L, 7);
    }

    @Test
    void saveMovieReturnsSuccessfulRepositoryResult() {
        ApiMovie apiMovie = new ApiMovie(
                "tt1",
                "Matrix",
                "1999",
                "Action",
                "Neo",
                "8.7"
        );

        SaveMovieResult expected = SaveMovieResult.success(10);

        when(mockRepository.saveMovie(apiMovie))
                .thenReturn(expected);

        SaveMovieResult result =
                createService().saveMovie(apiMovie);

        assertTrue(result.isSuccess());
        assertEquals(10, result.getMovieId());

        verify(mockRepository).saveMovie(apiMovie);
    }

    @Test
    void saveMovieReturnsRepositoryError() {
        ApiMovie apiMovie = new ApiMovie(
                "tt1",
                "Matrix",
                "1999",
                "Action",
                "Neo",
                "8.7"
        );

        SaveMovieResult expected = SaveMovieResult.error();

        when(mockRepository.saveMovie(apiMovie))
                .thenReturn(expected);

        SaveMovieResult result =
                createService().saveMovie(apiMovie);

        assertFalse(result.isSuccess());

        verify(mockRepository).saveMovie(apiMovie);
    }
}