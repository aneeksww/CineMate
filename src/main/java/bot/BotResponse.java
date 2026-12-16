package bot;

import java.util.ArrayList;
import java.util.List;

public class BotResponse {
    private final String text;
    private final String photoPath;
    private final List<List<Button>> keyboard;

    public BotResponse(String text, String photoPath, List<List<Button>> keyboard) {
        this.text = text;
        this.photoPath = photoPath;
        this.keyboard = keyboard;
    }

    public static BotResponse text(String text, List<List<Button>> keyboard) {
        return new BotResponse(text, null, keyboard);
    }

    public static BotResponse photo(String photoPath, String text, List<List<Button>> keyboard) {
        return new BotResponse(text, photoPath, keyboard);
    }

    public static BotResponse textOnly(String text) {
        return new BotResponse(text, null, new ArrayList<>());
    }

    public String getText() { return text; }
    public String getPhotoPath() { return photoPath; }
    public List<List<Button>> getKeyboard() { return keyboard; }
}