package bot;

import data.UserData;
import org.junit.jupiter.api.Test;
import service.CollectionService;
import service.MovieService;
import service.ReviewService;
import service.SharedCollectionService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class BotLogicTest {

    private BotLogic createLogic() {
        return new BotLogic(
                mock(UserData.class),
                mock(MovieService.class),
                mock(CollectionService.class),
                mock(ReviewService.class),
                mock(SharedCollectionService.class)
        );
    }

    @Test
    void testHelpCallbackReturnsHelpResponse() {
        BotLogic logic = createLogic();

        BotResponse response = logic.handleCallback(1L, "help");

        assertNotNull(response);
        assertNotNull(response.getText());
        assertTrue(response.getText().contains("Справка CineMate"));
        assertTrue(response.getText().contains("/start"));
        assertTrue(response.getText().contains("/help"));
        assertEquals("images/help.jpg", response.getPhotoPath());
        assertNotNull(response.getKeyboard());
        assertFalse(response.getKeyboard().isEmpty());
    }

    @Test
    void testHelpCommandReturnsHelpResponse() {
        BotLogic logic = createLogic();

        BotResponse response = logic.handleText(1L, "user", "/help");

        assertNotNull(response);
        assertTrue(response.getText().contains("Справка CineMate"));
        assertEquals("images/help.jpg", response.getPhotoPath());
        assertNotNull(response.getKeyboard());
        assertFalse(response.getKeyboard().isEmpty());
    }

    @Test
    void testHelpCommandWithBotUsernameReturnsHelpResponse() {
        BotLogic logic = createLogic();

        BotResponse response = logic.handleText(1L, "user", "/help@CineMateBot");

        assertNotNull(response);
        assertTrue(response.getText().contains("Справка CineMate"));
        assertEquals("images/help.jpg", response.getPhotoPath());
    }
}