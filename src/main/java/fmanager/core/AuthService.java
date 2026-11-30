package fmanager.core;

import fmanager.core.model.User;
import java.util.Locale;
import java.util.Optional;

public class AuthService {
  private final UserRepository users;
  private final int minPasswordLength;

  public AuthService(UserRepository users, int minPasswordLength) {
    this.users = users;
    this.minPasswordLength = minPasswordLength;
  }

  public void register(String login, String password) {
    String id = normalize(login);
    if (!id.matches("[a-z0-9_]{3,20}")) {
      throw new FinanceException("Login must have 3-20 characters: letters, digits or _");
    }
    if (password == null || password.length() < minPasswordLength) {
      throw new FinanceException("Password must have at least " + minPasswordLength + " characters");
    }
    if (users.find(id).isPresent()) {
      throw new FinanceException("User '" + id + "' already exists");
    }
    String salt = PasswordHasher.newSalt();
    users.save(new User(id, salt, PasswordHasher.hash(salt, password)));
  }

  public String login(String login, String password) {
    String id = normalize(login);
    Optional<User> user = users.find(id);
    if (!user.isPresent()
        || !PasswordHasher.matches(user.get().getSalt(), user.get().getPasswordHash(), password)) {
      throw new FinanceException("Invalid login or password");
    }
    return id;
  }

  private static String normalize(String login) {
    return login == null ? "" : login.trim().toLowerCase(Locale.ROOT);
  }
}
