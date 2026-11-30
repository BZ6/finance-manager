package fmanager.client;

import static org.junit.jupiter.api.Assertions.*;

import fmanager.core.AuthService;
import fmanager.core.WalletService;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import fmanager.server.command.CommandProcessor;
import fmanager.server.http.HttpApi;
import fmanager.server.session.SessionManager;
import fmanager.server.storage.FileWalletRepository;
import fmanager.server.storage.JsonUserRepository;

class EndToEndTest {
  @TempDir Path dir;
  HttpApi api;
  SessionManager sessions;

  void startServer() throws Exception {
    JsonUserRepository users = new JsonUserRepository(dir.resolve("data/users.json"));
    AuthService auth = new AuthService(users, 6);
    WalletService wallets = new WalletService(
        new FileWalletRepository(dir.resolve("data/wallets")), Clock.systemUTC(), 80);
    sessions = new SessionManager(() -> new CommandProcessor(auth, wallets));
    api = new HttpApi(sessions, "127.0.0.1", 0);
    api.start();
  }

  void stopServer() {
    api.stop();
    sessions.closeAll();
    api = null;
  }

  @BeforeEach void setUp() throws Exception { startServer(); }

  @AfterEach void tearDown() {
    if (api != null) {
      stopServer();
    }
  }

  TerminalClient newClient() {
    TerminalClient c = new TerminalClient(new ApiClient("http://127.0.0.1:" + api.port()));
    c.start();
    return c;
  }

  TerminalClient client(String login) {
    TerminalClient c = newClient();
    c.execute("register " + login + " secret1");
    assertTrue(c.execute("login " + login + " secret1").startsWith("Welcome"));
    return c;
  }

  @Test void clientsHaveIsolatedSessionsAndWallets() {
    TerminalClient a = client("alice");
    a.execute("income Salary 1000");
    TerminalClient b = newClient();
    assertTrue(b.execute("balance").contains("log in"));
    assertTrue(client("bob").execute("balance").contains("0 operations"));
    assertTrue(a.execute("balance").contains("1,000.00"));
  }

  @Test void dataSurvivesServerRestart() throws Exception {
    client("alice").execute("income Salary 500");
    stopServer();
    startServer();
    assertTrue(newClient().execute("login alice secret1").contains("500.00"));
  }

  @Test void reportIsWrittenToLocalFile() throws Exception {
    TerminalClient c = client("alice");
    c.execute("income Salary 1000");
    c.execute("expense \"Public utilities\" 300");
    c.execute("budget \"Public utilities\" 250");
    Path out = dir.resolve("out/report.txt");
    assertTrue(c.execute("report --file \"" + out + "\"").startsWith("Report saved"));
    String text = new String(Files.readAllBytes(out), StandardCharsets.UTF_8);
    assertTrue(text.contains("Total income: 1,000.00"));
    assertTrue(text.contains("Public utilities: budget 250.00, remaining -50.00"));
  }

  @Test void exportAndImportUseLocalFiles() {
    TerminalClient a = client("alice");
    a.execute("income Salary 1000");
    a.execute("expense Food 200");
    Path json = dir.resolve("out/snap.json");
    assertTrue(a.execute("export \"" + json + "\"").startsWith("Exported"));
    assertTrue(client("bob").execute("import \"" + json + "\"").contains("800.00"));
  }

  @Test void loopSavesOnEndOfInputAndEndsSession() throws Exception {
    TerminalClient c = newClient();
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    String script = "register alice secret1\nlogin alice secret1\nincome Salary 500\n";
    c.run(new BufferedReader(new StringReader(script)), new PrintStream(bytes, true, "UTF-8"));
    assertTrue(c.isFinished());
    assertTrue(new String(bytes.toByteArray(), StandardCharsets.UTF_8).contains("Wallet saved"));
    assertTrue(newClient().execute("login alice secret1").contains("500.00"));
  }

  @Test void unreachableServerFailsOnStart() {
    assertThrows(ApiException.class,
        () -> new TerminalClient(new ApiClient("http://127.0.0.1:1")).start());
  }

  @Test void fileErrorsAreFriendly() {
    TerminalClient a = client("alice");
    assertTrue(a.execute("import \"" + dir.resolve("nope.json") + "\"").contains("File not found"));
    assertTrue(a.execute("export \"" + dir.resolve("x.txt") + "\"").contains(".json"));
    Path out = dir.resolve("never.json");
    assertTrue(newClient().execute("export \"" + out + "\"").contains("log in"));
    assertFalse(Files.exists(out));
  }
}
