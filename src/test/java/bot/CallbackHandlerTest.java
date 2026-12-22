
package bot;

import model.Movie;
import service.ImportResult;
import repository.AddMovieResult;
import org.junit.jupiter.api.Test;
import service.CollectionService;
import service.MovieService;
import service.ReviewService;
import service.SharedCollectionService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CallbackHandlerTest {

    @Test
    void testReviewCallbackHandlerRejectsDeleteWithoutMenu() {
        ReviewService service = mock(ReviewService.class);
        ReviewCallbackHandler handler = new ReviewCallbackHandler(service);

        UserSession session = new UserSession();

        handler.handle(1L, "delreview_5", session);

        verify(service, never()).deleteReview(1L, 5);
    }

    @Test
    void testReviewCallbackHandlerCancelClearsState() {
        ReviewService service = mock(ReviewService.class);
        ReviewCallbackHandler handler = new ReviewCallbackHandler(service);

        UserSession session = new UserSession();
        session.setState(UserSession.State.AWAITING_REVIEW_MOVIE);

        BotResponse response = handler.handle(1L, "cancel_review", session);

        assertTrue(response.getText().contains("отменено"));
        assertEquals(UserSession.State.NONE, session.getState());
    }

    @Test
    void testCollectionCallbackHandlerDeleteMenuClearsOldState() {
        CollectionService service = mock(CollectionService.class);

        when(service.getUserMoviesList(1L)).thenReturn(
                List.of(new Movie(5, "Matrix", "Фантастика", "desc", "8.7"))
        );

        CollectionCallbackHandler handler = new CollectionCallbackHandler(
                "test_bot",
                service,
                mock(SharedCollectionService.class)
        );

        UserSession session = new UserSession();
        session.setState(UserSession.State.AWAITING_REVIEW_MOVIE);

        handler.handle(1L, "delete_movie_menu", session);

        assertEquals(UserSession.State.AWAITING_DELETE, session.getState());
    }

    @Test
    void testCollectionCallbackHandlerEmptyDeleteMenuDoesNotSetAwaitingState() {
        CollectionService service = mock(CollectionService.class);

        when(service.getUserMoviesList(1L)).thenReturn(List.of());

        CollectionCallbackHandler handler = new CollectionCallbackHandler(
                "test_bot",
                service,
                mock(SharedCollectionService.class)
        );

        UserSession session = new UserSession();
        session.setState(UserSession.State.AWAITING_DELETE);

        handler.handle(1L, "delete_movie_menu", session);

        assertEquals(UserSession.State.NONE, session.getState());
    }

    @Test
    void testReviewCallbackHandlerRejectsOldMovieButton() {
        ReviewService service = mock(ReviewService.class);
        ReviewCallbackHandler handler = new ReviewCallbackHandler(service);

        UserSession session = new UserSession();

        BotResponse response = handler.handle(1L, "revmovie_5", session);

        assertTrue(response.getText().contains("Сначала выбери фильм"));
        verify(service, never()).getUserMoviesForReview(1L);
    }

    @Test
    void testReviewCallbackHandlerRejectsInvalidCallbacks() {
        ReviewService service = mock(ReviewService.class);
        ReviewCallbackHandler handler = new ReviewCallbackHandler(service);

        UserSession session = new UserSession();

        assertFalse(handler.canHandle("revmovie_1234567890"));
        assertFalse(handler.canHandle("delreview_1234567890"));
        assertFalse(handler.canHandle("rating_999"));

        assertDoesNotThrow(() ->
                handler.handle(1L, "delreview_1234567890", session));

        assertDoesNotThrow(() ->
                handler.handle(1L, "revmovie_abc", session));
    }

    @Test
    void testReviewCallbackHandlerCanHandle() {
        ReviewCallbackHandler handler = new ReviewCallbackHandler(mock(ReviewService.class));

        assertTrue(handler.canHandle("my_reviews"));
        assertTrue(handler.canHandle("write_review"));
        assertTrue(handler.canHandle("delete_review_menu"));
        assertTrue(handler.canHandle("revmovie_1"));
        assertTrue(handler.canHandle("rating_9"));
        assertTrue(handler.canHandle("delreview_5"));
        assertFalse(handler.canHandle("my_movies"));
        assertFalse(handler.canHandle(null));
        assertFalse(handler.canHandle("revmovie_abc"));
        assertFalse(handler.canHandle("rating_abc"));
        assertFalse(handler.canHandle("delreview_abc"));
        assertTrue(handler.canHandle("rating_10"));
        assertFalse(handler.canHandle("rating_0"));
        assertFalse(handler.canHandle("rating_00"));
        assertFalse(handler.canHandle("rating_11"));
        assertFalse(handler.canHandle("rating_99"));
    }

    @Test
    void testReviewCallbackHandlerRatingWithoutMovie() {
        ReviewService service = mock(ReviewService.class);
        ReviewCallbackHandler handler = new ReviewCallbackHandler(service);
        UserSession session = new UserSession();

        BotResponse response = handler.handle(1L, "rating_9", session);

        assertTrue(response.getText().contains("Сначала выбери фильм"));
    }

    @Test
    void testReviewCallbackHandlerDeleteReview() {
        ReviewService service = mock(ReviewService.class);

        when(service.deleteReview(1L, 5))
                .thenReturn("🗑 Отзыв удалён.");

        ReviewCallbackHandler handler = new ReviewCallbackHandler(service);

        UserSession session = new UserSession();
        session.setState(UserSession.State.AWAITING_REVIEW_DELETE);

        BotResponse response = handler.handle(1L, "delreview_5", session);

        assertTrue(response.getText().contains("удалён"));
        assertEquals(UserSession.State.NONE, session.getState());

        verify(service, never()).userOwnsReview(1L, 5);
        verify(service).deleteReview(1L, 5);
        verify(service, never()).getUserReviewsList(1L);
    }

    @Test
    void testReviewCallbackHandlerDeleteReviewNotFound() {
        ReviewService service = mock(ReviewService.class);

        when(service.deleteReview(1L, 5))
                .thenReturn("Отзыв не найден.");

        ReviewCallbackHandler handler = new ReviewCallbackHandler(service);

        UserSession session = new UserSession();
        session.setState(UserSession.State.AWAITING_REVIEW_DELETE);

        BotResponse response = handler.handle(1L, "delreview_5", session);

        assertTrue(response.getText().contains("не найден"));
        verify(service).deleteReview(1L, 5);
        verify(service, never()).userOwnsReview(1L, 5);
    }

    @Test
    void testBaseMovieCallbackHandlerCanHandle() {
        BaseMovieCallbackHandler handler = new BaseMovieCallbackHandler(mock(MovieService.class));

        assertTrue(handler.canHandle("local_movies"));
        assertTrue(handler.canHandle("random_local"));
        assertTrue(handler.canHandle("genre_4"));
        assertTrue(handler.canHandle("random_genre_4"));
        assertTrue(handler.canHandle("add_from_base_1"));
        assertFalse(handler.canHandle("my_reviews"));
    }

    @Test
    void testBaseMovieCallbackHandlerAddFromBase() {
        MovieService service = mock(MovieService.class);
        when(service.addMovie(anyLong(), anyInt()))
                .thenReturn(AddMovieResult.ADDED);
        BaseMovieCallbackHandler handler = new BaseMovieCallbackHandler(service);

        BotResponse response = handler.handle(1L, "add_from_base_10", new UserSession());

        assertTrue(response.getText().contains("добавлен"));
        verify(service).addMovie(1L, 10);
    }

    @Test
    void testCollectionCallbackHandlerCanHandle() {
        CollectionCallbackHandler handler = new CollectionCallbackHandler(
                "test_bot",
                mock(CollectionService.class),
                mock(SharedCollectionService.class));

        assertFalse(handler.canHandle(null));
        assertFalse(handler.canHandle("delete_0"));
        assertFalse(handler.canHandle("delete_abc"));
        assertFalse(handler.canHandle("delete_1234567890"));
        assertTrue(handler.canHandle("my_movies"));
        assertTrue(handler.canHandle("random_mine"));
        assertTrue(handler.canHandle("delete_movie_menu"));
        assertTrue(handler.canHandle("delete_5"));
        assertTrue(handler.canHandle("share_collection"));
        assertTrue(handler.canHandle("revoke_share"));
        assertTrue(handler.canHandle("import_shared_abc"));
        assertFalse(handler.canHandle("delete_review_menu"));
        assertFalse(handler.canHandle("delete_abc"));
        assertFalse(handler.canHandle("delete_"));
    }

    @Test
    void testCollectionCallbackHandlerDeleteMovieClearsState() {
        CollectionService service = mock(CollectionService.class);

        when(service.deleteFromUserCollection(1L, 5))
                .thenReturn("Фильм удален из подборки.");

        CollectionCallbackHandler handler = new CollectionCallbackHandler(
                "test_bot",
                service,
                mock(SharedCollectionService.class)
        );

        UserSession session = new UserSession();
        session.setState(UserSession.State.AWAITING_DELETE);

        BotResponse response = handler.handle(1L, "delete_5", session);

        assertTrue(response.getText().contains("удален"));
        assertEquals(UserSession.State.NONE, session.getState());

        verify(service, never()).userHasMovie(1L, 5);
        verify(service).deleteFromUserCollection(1L, 5);
    }

    @Test
    void testCollectionCallbackHandlerDeleteMovieNotFound() {
        CollectionService service = mock(CollectionService.class);

        when(service.deleteFromUserCollection(1L, 5))
                .thenReturn("Фильм не найден в подборке.");

        CollectionCallbackHandler handler = new CollectionCallbackHandler(
                "test_bot",
                service,
                mock(SharedCollectionService.class)
        );

        UserSession session = new UserSession();
        session.setState(UserSession.State.AWAITING_DELETE);

        BotResponse response = handler.handle(1L, "delete_5", session);

        assertTrue(response.getText().contains("не найден"));
        verify(service).deleteFromUserCollection(1L, 5);
        verify(service, never()).userHasMovie(1L, 5);
    }

    @Test
    void testCollectionCallbackHandlerShareCollection() {
        CollectionService collectionService = mock(CollectionService.class);
        SharedCollectionService sharedService = mock(SharedCollectionService.class);
        when(collectionService.getUserMoviesList(1L)).thenReturn(
                List.of(new Movie(1, "Matrix", "Фантастика", "desc", "8.7")));
        when(sharedService.createShareToken(1L)).thenReturn("abc");

        CollectionCallbackHandler handler = new CollectionCallbackHandler(
                "test_bot", collectionService, sharedService);

        BotResponse response = handler.handle(1L, "share_collection", new UserSession());

        assertTrue(response.getText().contains("test_bot"));
        assertTrue(response.getText().contains("share_abc"));
        verify(sharedService).createShareToken(1L);
    }

    @Test
    void testCollectionCallbackHandlerImportShared() {
        CollectionService collectionService = mock(CollectionService.class);
        SharedCollectionService sharedService = mock(SharedCollectionService.class);
        when(sharedService.importSharedCollectionResult("abc", 1L))
                .thenReturn(ImportResult.SUCCESS);

        CollectionCallbackHandler handler = new CollectionCallbackHandler(
                "test_bot", collectionService, sharedService);

        BotResponse response = handler.handle(1L, "import_shared_abc", new UserSession());

        assertTrue(response.getText().contains("Импорт"));
        verify(sharedService).importSharedCollectionResult("abc", 1L);
    }

    @Test
    void testCollectionCallbackHandlerRejectsDeleteWithoutAwaitingState() {
        CollectionService service = mock(CollectionService.class);

        CollectionCallbackHandler handler = new CollectionCallbackHandler(
                "test_bot",
                service,
                mock(SharedCollectionService.class)
        );

        UserSession session = new UserSession();

        handler.handle(1L, "delete_5", session);

        verify(service, never()).deleteFromUserCollection(anyLong(), anyInt());
        verify(service, never()).userHasMovie(anyLong(), anyInt());
        assertEquals(UserSession.State.NONE, session.getState());
    }
}
