package fmanager.server;

import fmanager.common.Settings;
import fmanager.core.AuthService;
import fmanager.core.UserRepository;
import fmanager.core.WalletService;
import java.nio.file.Path;
import java.time.Clock;
import fmanager.server.command.CommandProcessor;
import fmanager.server.http.HttpApi;
import fmanager.server.session.SessionManager;
import fmanager.server.storage.FileWalletRepository;
import fmanager.server.storage.JsonUserRepository;

public class ServerMain {
  public static void main(String[] args) throws Exception {
    Settings s = new Settings();
    Path dir = Path.of(s.text("data.dir"));
    UserRepository users = new JsonUserRepository(dir.resolve("users.json"));
    AuthService auth = new AuthService(users, s.number("password.min.length"));
    WalletService wallets = new WalletService(new FileWalletRepository(dir.resolve("wallets")),
        Clock.systemDefaultZone(), s.number("budget.warning.percent"));
    SessionManager sessions = new SessionManager(() -> new CommandProcessor(auth, wallets));
    HttpApi api = new HttpApi(sessions, s.text("server.host"), s.number("server.port"));

    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
      ServerLog.info("Shutting down, saving wallets...");
      api.stop();
      sessions.closeAll();
      ServerLog.info("Done.");
    }));

    api.start();
    ServerLog.info("Server started at " + s.text("server.host") + ":" + api.port()
        + ", data in " + dir.toAbsolutePath() + ". Press Ctrl+C to stop.");
  }
}
