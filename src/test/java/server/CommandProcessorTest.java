package fmanager.server;

import static org.junit.jupiter.api.Assertions.*;

import fmanager.core.AuthService;
import fmanager.core.WalletService;
import java.nio.file.Path;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import fmanager.server.command.CommandProcessor;
import fmanager.server.storage.FileWalletRepository;
import fmanager.server.storage.JsonUserRepository;

class CommandProcessorTest {
  @TempDir Path dir;

  CommandProcessor newProcessor() {
    JsonUserRepository users = new JsonUserRepository(dir.resolve("users.json"));
    return new CommandProcessor(new AuthService(users, 6),
        new WalletService(new FileWalletRepository(dir.resolve("wallets")), Clock.systemUTC(), 80));
  }

  static String run(CommandProcessor p, String line) {
    return p.execute(line, null).output;
  }

  @Test void dataIsSavedOnExitAndLoadedOnLogin() {
    CommandProcessor first = newProcessor();
    run(first, "register alice secret1");
    run(first, "login alice secret1");
    run(first, "income Salary 1000");
    run(first, "expense Food 200");
    assertTrue(run(first, "exit").contains("saved"));
    assertTrue(first.isFinished());

    CommandProcessor second = newProcessor();
    assertTrue(run(second, "login alice secret1").contains("800.00"));
    assertTrue(run(second, "history").contains("Food"));
  }

  @Test void closeSavesWalletOfLoggedInUser() {
    CommandProcessor first = newProcessor();
    run(first, "register alice secret1");
    run(first, "login alice secret1");
    run(first, "income Salary 500");
    first.close();
    assertTrue(run(newProcessor(), "login alice secret1").contains("500.00"));
  }

  @Test void inputIsValidatedWithFriendlyMessages() {
    CommandProcessor p = newProcessor();
    assertTrue(run(p, "income Salary 100").contains("log in"));
    run(p, "register alice secret1");
    run(p, "login alice secret1");
    assertTrue(run(p, "income Salary abc").contains("must be a number"));
    assertFalse(p.execute("income Salary -5", null).ok);
    assertTrue(run(p, "expense Food").contains("Usage"));
    assertTrue(run(p, "report --from 31-12-2025").contains("Date must look like"));
    assertTrue(run(p, "report --cat Nothing").contains("Category not found: Nothing"));
    assertTrue(run(p, "income \"Unclosed 5").contains("Unclosed quote"));
    assertTrue(run(p, "dance").contains("help"));
    assertTrue(run(p, "login alice secret1").contains("Already logged in"));
  }

  @Test void alertsAreShownForExceededBudget() {
    CommandProcessor p = newProcessor();
    run(p, "register alice secret1");
    run(p, "login alice secret1");
    run(p, "income Salary 1000");
    run(p, "budget Food 100");
    assertTrue(run(p, "expense Food 150").contains("[ALERT] Budget exceeded"));
  }

  @Test void exportAndImportUseTextPayload() {
    CommandProcessor alice = newProcessor();
    run(alice, "register alice secret1");
    run(alice, "register bob secret2");
    run(alice, "login alice secret1");
    run(alice, "income Salary 1000");
    String json = run(alice, "export");

    CommandProcessor bob = newProcessor();
    run(bob, "login bob secret2");
    assertTrue(bob.execute("import", json).output.contains("1,000.00"));
    assertFalse(bob.execute("import", null).ok);
    assertFalse(bob.execute("import", "garbage").ok);
  }

  @Test void reportShowsTotalsAndBudgetRemainder() {
    CommandProcessor p = newProcessor();
    run(p, "register alice secret1");
    run(p, "login alice secret1");
    run(p, "income Salary 1000");
    run(p, "expense \"Public utilities\" 300");
    run(p, "budget \"Public utilities\" 250");
    String text = run(p, "report");
    assertTrue(text.contains("Total income: 1,000.00"));
    assertTrue(text.contains("Public utilities: budget 250.00, remaining -50.00"));
  }
}
