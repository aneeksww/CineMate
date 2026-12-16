package bot;

public class Button {
    private final String text;
    private final String callbackData;

    public Button(String text, String callbackData) {
        this.text = text;
        this.callbackData = callbackData;
    }

    public String getText() { return text; }
    public String getCallbackData() { return callbackData; }
}