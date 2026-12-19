package bot;

public interface ICallbackHandler {
    boolean canHandle(String data);
    BotResponse handle(long userId, String data, UserSession session);
}