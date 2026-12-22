package repository;

public interface IUserRepository {

    boolean saveUser(long chatId, String username);
}