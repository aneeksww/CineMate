
package bot;

import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.DeleteMessage;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.api.objects.photo.PhotoSize;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import data.UserData;
import service.CollectionService;
import service.MovieService;
import service.ReviewService;
import service.SharedCollectionService;

public class CineMateBot implements LongPollingUpdateConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(CineMateBot.class);

    private static final Map<String, String> PHOTO_FILE_IDS =
            new ConcurrentHashMap<>();

    private final TelegramClient telegramClient;
    private final BotLogic logic;

    public CineMateBot(
            String token,
            MovieService movieService,
            CollectionService collectionService,
            ReviewService reviewService,
            UserData userData,
            SharedCollectionService sharedCollectionService,
            String botUsername
    ) {
        this.telegramClient = new OkHttpTelegramClient(token);
        this.logic = new BotLogic(
                userData,
                movieService,
                collectionService,
                reviewService,
                sharedCollectionService,
                botUsername
        );
    }

    @Override
    public void consume(List<Update> updates) {
        for (Update update : updates) {
            try {
                if (update.hasCallbackQuery()) {
                    String data = update.getCallbackQuery().getData();
                    long chatId = update.getCallbackQuery()
                            .getMessage().getChatId();
                    int messageId = update.getCallbackQuery()
                            .getMessage().getMessageId();
                    long userId = update.getCallbackQuery()
                            .getFrom().getId();
                    String callbackQueryId =
                            update.getCallbackQuery().getId();

                    try {
                        telegramClient.execute(
                                AnswerCallbackQuery.builder()
                                        .callbackQueryId(callbackQueryId)
                                        .build()
                        );
                    } catch (TelegramApiException e) {
                        log.warn(
                                "Не удалось подтвердить callback query",
                                e
                        );
                    }

                    deleteMessage(chatId, messageId);

                    BotResponse response =
                            logic.handleCallback(userId, data);

                    sendResponse(chatId, response);

                } else if (update.hasMessage()
                        && update.getMessage().hasText()) {

                    String text = update.getMessage().getText();
                    long chatId = update.getMessage().getChatId();
                    long userId = update.getMessage().getFrom().getId();
                    String username =
                            update.getMessage().getFrom().getUserName();

                    BotResponse response =
                            logic.handleText(userId, username, text);

                    sendResponse(chatId, response);
                }

            } catch (Exception e) {
                log.error(
                        "Ошибка обработки update {}",
                        update.getUpdateId(),
                        e
                );
            }
        }
    }

    private void sendResponse(long chatId, BotResponse response) {
        InlineKeyboardMarkup markup =
                toMarkup(response.getKeyboard());

        if (response.getPhotoPath() != null) {
            sendPhoto(
                    chatId,
                    response.getPhotoPath(),
                    response.getText(),
                    markup
            );
        } else {
            sendMsg(chatId, response.getText(), markup);
        }
    }

    private InlineKeyboardMarkup toMarkup(List<List<Button>> rows) {
        if (rows == null || rows.isEmpty()) {
            return null;
        }

        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder =
                InlineKeyboardMarkup.builder();

        for (List<Button> row : rows) {
            List<InlineKeyboardButton> buttons = new ArrayList<>();

            for (Button b : row) {
                buttons.add(
                        InlineKeyboardButton.builder()
                                .text(b.getText())
                                .callbackData(b.getCallbackData())
                                .build()
                );
            }

            builder.keyboardRow(new InlineKeyboardRow(buttons));
        }

        return builder.build();
    }

    private void sendMsg(
            long chatId,
            String text,
            InlineKeyboardMarkup markup
    ) {
        SendMessage msg = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .parseMode("HTML")
                .replyMarkup(markup)
                .build();

        try {
            telegramClient.execute(msg);
        } catch (TelegramApiException e) {
            log.error("Ошибка отправки сообщения", e);
        }
    }

    private void sendPhoto(
            long chatId,
            String imagePath,
            String caption,
            InlineKeyboardMarkup markup
    ) {
        String cachedFileId = PHOTO_FILE_IDS.get(imagePath);

        if (cachedFileId != null) {
            try {
                sendCachedPhoto(
                        chatId,
                        cachedFileId,
                        caption,
                        markup
                );
                return;

            } catch (TelegramApiException e) {
                log.warn(
                        "Не удалось отправить фото по сохранённому file_id. "
                                + "Загружаем изображение заново: {}",
                        imagePath,
                        e
                );

                PHOTO_FILE_IDS.remove(imagePath, cachedFileId);
            }
        }

        uploadAndCachePhoto(
                chatId,
                imagePath,
                caption,
                markup
        );
    }

    private void sendCachedPhoto(
            long chatId,
            String fileId,
            String caption,
            InlineKeyboardMarkup markup
    ) throws TelegramApiException {

        SendPhoto msg = SendPhoto.builder()
                .chatId(chatId)
                .photo(new InputFile(fileId))
                .caption(caption)
                .parseMode("HTML")
                .replyMarkup(markup)
                .build();

        telegramClient.execute(msg);
    }

    private void uploadAndCachePhoto(
            long chatId,
            String imagePath,
            String caption,
            InlineKeyboardMarkup markup
    ) {
        try (InputStream is = getClass()
                .getClassLoader()
                .getResourceAsStream(imagePath)) {

            if (is == null) {
                sendMsg(chatId, caption, markup);
                return;
            }

            InputFile photo = new InputFile(is, imagePath);

            SendPhoto msg = SendPhoto.builder()
                    .chatId(chatId)
                    .photo(photo)
                    .caption(caption)
                    .parseMode("HTML")
                    .replyMarkup(markup)
                    .build();

            Message sentMessage = telegramClient.execute(msg);

            if (sentMessage != null
                    && sentMessage.getPhoto() != null
                    && !sentMessage.getPhoto().isEmpty()) {

                List<PhotoSize> photos = sentMessage.getPhoto();

                // Telegram возвращает варианты разного размера.
                // Последний элемент обычно соответствует наибольшему размеру.
                String fileId = photos.get(photos.size() - 1)
                        .getFileId();

                if (fileId != null && !fileId.isBlank()) {
                    PHOTO_FILE_IDS.put(imagePath, fileId);
                }
            }

        } catch (TelegramApiException | IOException e) {
            log.error("Ошибка отправки фото {}", imagePath, e);
        }
    }

    private void deleteMessage(long chatId, int messageId) {
        try {
            telegramClient.execute(
                    new DeleteMessage(
                            String.valueOf(chatId),
                            messageId
                    )
            );
        } catch (TelegramApiException e) {
            log.warn(
                    "Не удалось удалить сообщение {}",
                    messageId,
                    e
            );
        }
    }
}
