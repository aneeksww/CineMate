
package service;

import model.Movie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import repository.IMovieRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CollectionServiceTest {

    @Mock
    private IMovieRepository movieRepository;

    private CollectionService collectionService;

    @BeforeEach
    void setUp() {
        collectionService = new CollectionService(movieRepository);
    }

    private Movie createMovie(int id, String title,
                              String description, String rating) {
        return new Movie(
                id,
                title,
                "Фантастика",
                description,
                rating
        );
    }

    @Test
    void getUserMoviesReturnsMovies() {
        when(movieRepository.getUserMovies(123L))
                .thenReturn(List.of(
                        createMovie(1, "Interstellar", "Space movie", "8.7")
                ));

        String result = collectionService.getUserMovies(123L);

        assertTrue(result.contains("Ваша подборка:"));
        assertTrue(result.contains("Interstellar"));
        assertTrue(result.contains("8.7"));

        verify(movieRepository).getUserMovies(123L);
    }

    @Test
    void getUserMoviesReturnsMessageWhenCollectionIsEmpty() {
        when(movieRepository.getUserMovies(123L))
                .thenReturn(List.of());

        String result = collectionService.getUserMovies(123L);

        assertEquals("В вашей подборке пока нет фильмов.", result);
    }

    @Test
    void getUserMoviesReturnsMessageWhenRepositoryReturnsNull() {
        when(movieRepository.getUserMovies(123L))
                .thenReturn(null);

        String result = collectionService.getUserMovies(123L);

        assertEquals("Подборка не найдена", result);
    }

    @Test
    void getUserMoviesEscapesHtml() {
        when(movieRepository.getUserMovies(123L))
                .thenReturn(List.of(
                        createMovie(
                                1,
                                "<script>Matrix</script>",
                                "Description",
                                "8.0"
                        )
                ));

        String result = collectionService.getUserMovies(123L);

        assertTrue(result.contains(
                "&lt;script&gt;Matrix&lt;/script&gt;"
        ));
        assertFalse(result.contains("<script>"));
    }

    @Test
    void getUserMoviesEscapesAllHtmlSpecialCharacters() {
        when(movieRepository.getUserMovies(123L))
                .thenReturn(List.of(
                        createMovie(
                                1,
                                "Tom & Jerry <Movie> \"Best\" 'Film'",
                                "Description",
                                "8.0"
                        )
                ));

        String result = collectionService.getUserMovies(123L);

        assertTrue(result.contains("&amp;"));
        assertTrue(result.contains("&lt;Movie&gt;"));
        assertFalse(result.contains("<Movie>"));
    }

    @Test
    void getUserMoviesDoesNotReturnMoviesOfAnotherUser() {
        when(movieRepository.getUserMovies(456L))
                .thenReturn(List.of());

        String result = collectionService.getUserMovies(456L);

        assertEquals("В вашей подборке пока нет фильмов.", result);

        verify(movieRepository).getUserMovies(456L);
    }

    @Test
    void getRandomFromUserReturnsMovie() {
        when(movieRepository.getRandomFromUser(123L))
                .thenReturn(createMovie(
                        1,
                        "Interstellar",
                        "Space movie",
                        "8.7"
                ));

        String result = collectionService.getRandomFromUser(123L);

        assertTrue(result.contains("Interstellar"));
        assertTrue(result.contains("Space movie"));
        assertTrue(result.contains("8.7"));
    }

    @Test
    void getRandomFromUserReturnsMessageWhenCollectionIsEmpty() {
        when(movieRepository.getRandomFromUser(123L))
                .thenReturn(null);

        String result = collectionService.getRandomFromUser(123L);

        assertEquals("В вашей подборке нет фильмов.", result);
    }

    @Test
    void getRandomFromUserEscapesHtml() {
        when(movieRepository.getRandomFromUser(123L))
                .thenReturn(createMovie(
                        1,
                        "<Matrix>",
                        "<script>alert</script>",
                        "8.0"
                ));

        String result = collectionService.getRandomFromUser(123L);

        assertTrue(result.contains("&lt;Matrix&gt;"));
        assertTrue(result.contains(
                "&lt;script&gt;alert&lt;/script&gt;"
        ));
        assertFalse(result.contains("<script>"));
    }

    @Test
    void getRandomFromUserUsesCorrectUserId() {
        when(movieRepository.getRandomFromUser(456L))
                .thenReturn(null);

        collectionService.getRandomFromUser(456L);

        verify(movieRepository).getRandomFromUser(456L);
    }

    @Test
    void deleteFromUserCollectionDeletesMovie() {
        when(movieRepository.deleteFromUserCollection(123L, 1))
                .thenReturn(true);

        String result =
                collectionService.deleteFromUserCollection(123L, 1);

        assertEquals("Фильм удален из подборки.", result);

        verify(movieRepository).deleteFromUserCollection(123L, 1);
    }

    @Test
    void deleteFromUserCollectionReturnsMessageWhenMovieNotFound() {
        when(movieRepository.deleteFromUserCollection(123L, 999))
                .thenReturn(false);

        String result =
                collectionService.deleteFromUserCollection(123L, 999);

        assertEquals("Фильм не найден в подборке.", result);
    }

    @Test
    void deleteFromUserCollectionUsesCorrectUserId() {
        when(movieRepository.deleteFromUserCollection(456L, 1))
                .thenReturn(false);

        collectionService.deleteFromUserCollection(456L, 1);

        verify(movieRepository).deleteFromUserCollection(456L, 1);
    }

    @Test
    void getUserMoviesListReturnsMovies() {
        List<Movie> expected = List.of(
                createMovie(1, "Interstellar", "Space movie", "8.7")
        );

        when(movieRepository.getUserMovies(123L))
                .thenReturn(expected);

        List<Movie> movies = collectionService.getUserMoviesList(123L);

        assertEquals(1, movies.size());
        assertEquals("Interstellar", movies.get(0).getTitle());
        assertEquals("8.7", movies.get(0).getRating());
    }

    @Test
    void getUserMoviesListReturnsEmptyListWhenCollectionIsEmpty() {
        when(movieRepository.getUserMovies(123L))
                .thenReturn(List.of());

        List<Movie> movies = collectionService.getUserMoviesList(123L);

        assertNotNull(movies);
        assertTrue(movies.isEmpty());
    }

    @Test
    void getUserMoviesListUsesCorrectUserId() {
        when(movieRepository.getUserMovies(456L))
                .thenReturn(List.of());

        collectionService.getUserMoviesList(456L);

        verify(movieRepository).getUserMovies(456L);
    }

    @Test
    void getUserMoviesAndListUseSameRepositoryMethod() {
        List<Movie> expected = List.of(
                createMovie(1, "Matrix", "Sci-fi", "8.7")
        );

        when(movieRepository.getUserMovies(123L))
                .thenReturn(expected);

        collectionService.getUserMovies(123L);
        collectionService.getUserMoviesList(123L);

        verify(movieRepository, times(2)).getUserMovies(123L);
    }
}
