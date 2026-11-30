package fmanager.server.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fmanager.core.FinanceException;
import fmanager.core.UserRepository;
import fmanager.core.model.User;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
public class JsonUserRepository implements UserRepository {
  private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
  private final Path file;
  private final Map<String, User> users = new LinkedHashMap<>();

  public JsonUserRepository(Path file) {
    this.file = file;
    if (Files.exists(file)) {
      try {
        for (User u : GSON.fromJson(FileUtil.read(file), User[].class)) {
          users.put(u.getLogin(), u);
        }
      } catch (IOException | RuntimeException e) {
        throw new FinanceException("Users file " + file + " is corrupted or unreadable");
      }
    }
  }

  @Override public Optional<User> find(String login) { return Optional.ofNullable(users.get(login)); }

  @Override public void save(User user) {
    users.put(user.getLogin(), user);
    FileUtil.write(file, GSON.toJson(users.values()));
  }
}
