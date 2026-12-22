package data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import repository.IUserRepository;

public class UserData {

    private static final Logger log =
            LoggerFactory.getLogger(UserData.class);

    private final IUserRepository userRepository;

    public UserData(IUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void saveUser(long chatId, String username) {
        boolean saved = userRepository.saveUser(chatId, username);

        if (!saved) {
            log.error("Не удалось сохранить пользователя {}", chatId);
        }
    }
}