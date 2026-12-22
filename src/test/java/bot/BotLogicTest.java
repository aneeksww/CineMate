package bot;

import service.MovieSearchResult;
import service.MovieSearchStatus;
import data.UserData;
import model.ApiMovie;
import model.Movie;
import org.junit.jupiter.api.Test;
import service.CollectionService;
import service.MovieService;
import service.ReviewService;
import service.SharedCollectionService;
import repository.AddMovieResult;
import repository.SaveMovieResult;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BotLogicTest {

    private BotLogic createLogic() {
        return new BotLogic(
                mock(UserData.class),
                mock(MovieService.class),
                mock(CollectionService.class),
                mock(ReviewService.class),
                mock(SharedCollectionService.class),
                "test_bot"
        );
    }

    private BotLogic createLogic(UserData userData, MovieService movieService,
                                 CollectionService collectionService,
                                 ReviewService reviewService,
                                 SharedCollectionService sharedCollectionService) {
        return new BotLogic(userData, movieService, collectionService,
                reviewService, sharedCollectionService, "test_bot");
    }

    @Test
    void testHelpCallbackReturnsHelpResponse() {
        BotLogic logic = createLogic();
        BotResponse response = logic.handleCallback(1L, "help");

        assertNotNull(response);
        assertTrue(response.getText().contains("Справка CineMate"));
        assertEquals("images/help.jpg", response.getPhotoPath());
        assertNotNull(response.getKeyboard());
        assertFalse(response.getKeyboard().isEmpty());
    }

    @Test
    void testHelpCommandReturnsHelpResponse() {
        BotLogic logic = createLogic();
        BotResponse response = logic.handleText(1L, "user", "/help");

        assertTrue(response.getText().contains("Справка CineMate"));
        assertEquals("images/help.jpg", response.getPhotoPath());
    }

    @Test
    void testHelpCommandWithBotUsernameReturnsHelpResponse() {
        BotLogic logic = createLogic();
        BotResponse response = logic.handleText(1L, "user", "/help@CineMateBot");

        assertTrue(response.getText().contains("Справка CineMate"));
        assertEquals("images/help.jpg", response.getPhotoPath());
    }

    @Test
    void testAddMovieFlow() {
        MovieService movieService = mock(MovieService.class);
        ApiMovie apiMovie = new ApiMovie("tt1", "Matrix", "1999", "Action", "Neo", "8.7");
        when(movieService.searchMovieByTitle("Matrix"))
                .thenReturn(new MovieSearchResult(MovieSearchStatus.FOUND, apiMovie));        when(movieService.saveMovie(apiMovie))
                .thenReturn(SaveMovieResult.success(10));
        when(movieService.addMovie(1L, 10))
                .thenReturn(AddMovieResult.ADDED);
        BotLogic logic = createLogic(mock(UserData.class), movieService,
                mock(CollectionService.class), mock(ReviewService.class),
                mock(SharedCollectionService.class));

        logic.handleCallback(1L, "add_movie");
        BotResponse found = logic.handleText(1L, "user", "Matrix");
        assertTrue(found.getText().contains("Matrix"));

        BotResponse confirmed = logic.handleCallback(1L, "confirm_add_movie");
        assertTrue(confirmed.getText().contains("добавлен"));
        verify(movieService).addMovie(1L, 10);
    }

    @Test
    void testReviewFlow() {
        ReviewService reviewService = mock(ReviewService.class);
        when(reviewService.getUserMoviesForReview(1L))
                .thenReturn(List.of(new Movie(1, "Matrix", "Фантастика", "desc", "8.7")));
        when(reviewService.addReview(1L, 1, 9, "Good"))
                .thenReturn("✅ Отзыв успешно добавлен!");

        BotLogic logic = createLogic(mock(UserData.class), mock(MovieService.class),
                mock(CollectionService.class), reviewService,
                mock(SharedCollectionService.class));

        logic.handleCallback(1L, "write_review");
        logic.handleCallback(1L, "revmovie_1");
        logic.handleCallback(1L, "rating_9");
        BotResponse result = logic.handleText(1L, "user", "Good");

        assertTrue(result.getText().contains("Отзыв"));
        verify(reviewService).addReview(1L, 1, 9, "Good");
    }

    @Test
    void testCancelClearsState() {
        MovieService movieService = mock(MovieService.class);

        BotLogic logic = createLogic(
                mock(UserData.class),
                movieService,
                mock(CollectionService.class),
                mock(ReviewService.class),
                mock(SharedCollectionService.class)
        );

        logic.handleCallback(1L, "add_movie");
        BotResponse response = logic.handleCallback(1L, "cancel_add");

        assertTrue(response.getText().contains("отменено"));

        logic.handleText(1L, "user", "Matrix");

        verifyNoInteractions(movieService);
    }
}