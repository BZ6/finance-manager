package fmanager.server.command;

import fmanager.common.Tokenizer;
import fmanager.core.AuthService;
import fmanager.core.FinanceException;
import fmanager.core.Money;
import fmanager.core.WalletService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import fmanager.server.ServerLog;
import fmanager.server.storage.WalletJson;

public class CommandProcessor {
  public static final class Result {
    public final String output;
    public final boolean ok;
    public final boolean finished;

    Result(String output, boolean ok, boolean finished) {
      this.output = output;
      this.ok = ok;
      this.finished = finished;
    }
  }

  private static final String HELP = String.join("\n",
      "Commands (quote values with spaces: \"Public utilities\"):",
      "  register <login> <password>      create an account",
      "  login <login> <password>         log in (loads your wallet)",
      "  logout                           save the wallet and log out",
      "  income <category> <amount>       add income, e.g. income Salary 20000",
      "  expense <category> <amount>      add expense, e.g. expense Food 300",
      "  budget <category> <amount>       set or change a category budget",
      "  budget-remove <category>         remove a category budget",
      "  rename-category <old> <new>      rename a category",
      "  balance                          current balance",
      "  history                          all operations",
      "  report [--cat a,b] [--from yyyy-MM-dd] [--to yyyy-MM-dd] [--file path]",
      "                                   statistics to the terminal or to a local file",
      "  export <file.json>               export the wallet to a local file",
      "  import <file.json>               replace the wallet with a local JSON snapshot",
      "  help                             this help",
      "  exit                             save and quit");

  private final AuthService auth;
  private final WalletService wallets;
  private String user;
  private boolean finished;

  public CommandProcessor(AuthService auth, WalletService wallets) {
    this.auth = auth;
    this.wallets = wallets;
  }

  public boolean isFinished() { return finished; }

  public void close() {
    if (user != null) {
      wallets.save(user);
    }
  }

  public Result execute(String line, String payload) {
    try {
      List<String> a = Tokenizer.tokenize(line);
      return new Result(a.isEmpty() ? "" : dispatch(a, payload), true, finished);
    } catch (FinanceException | IllegalArgumentException e) {
      return new Result("Error: " + e.getMessage(), false, finished);
    } catch (RuntimeException e) {
      ServerLog.error("Unexpected failure: " + e);
      return new Result("Error: internal server error", false, finished);
    }
  }

  private String dispatch(List<String> a, String payload) {
    switch (a.get(0).toLowerCase(Locale.ROOT)) {
      case "help":
        return HELP;
      case "register":
        need(a, 3, "register <login> <password>");
        auth.register(a.get(1), a.get(2));
        return "Registered. Now run: login " + a.get(1) + " <password>";
      case "login":
        return login(a);
      case "logout":
        return logout();
      case "exit":
        return exit();
      case "income":
        need(a, 3, "income <category> <amount>");
        wallets.addIncome(requireUser(), a.get(1), amount(a.get(2)));
        return "Income added: " + a.get(1) + " " + a.get(2);
      case "expense":
        need(a, 3, "expense <category> <amount>");
        return "Expense added: " + a.get(1) + " " + a.get(2)
            + alerts(wallets.addExpense(requireUser(), a.get(1), amount(a.get(2))));
      case "budget":
        need(a, 3, "budget <category> <amount>");
        return "Budget set: " + a.get(1) + " = " + a.get(2)
            + alerts(wallets.setBudget(requireUser(), a.get(1), amount(a.get(2))));
      case "budget-remove":
        need(a, 2, "budget-remove <category>");
        wallets.removeBudget(requireUser(), a.get(1));
        return "Budget removed";
      case "rename-category":
        need(a, 3, "rename-category <old> <new>");
        wallets.renameCategory(requireUser(), a.get(1), a.get(2));
        return "Category renamed";
      case "balance":
        return balanceLine(requireUser());
      case "history":
        return ReportFormatter.history(wallets.history(requireUser()));
      case "report":
        return report(a);
      case "export":
        need(a, 1, "export <file.json>");
        return WalletJson.toText(wallets.wallet(requireUser()));
      case "import":
        return importSnapshot(payload);
      default:
        throw new FinanceException("Unknown command '" + a.get(0) + "'. Type help.");
    }
  }

  private String login(List<String> a) {
    need(a, 3, "login <login> <password>");
    if (user != null) {
      throw new FinanceException("Already logged in as " + user + ". Run logout first");
    }
    user = auth.login(a.get(1), a.get(2));
    return "Welcome, " + user + ". " + balanceLine(user);
  }

  private String logout() {
    String u = requireUser();
    wallets.save(u);
    user = null;
    return "Wallet of " + u + " saved. Logged out.";
  }

  private String exit() {
    boolean wasLoggedIn = user != null;
    close();
    finished = true;
    return wasLoggedIn ? "Wallet saved. Bye." : "Bye.";
  }

  private String report(List<String> a) {
    String u = requireUser();
    List<String> categories = new ArrayList<>();
    LocalDate from = null;
    LocalDate to = null;
    for (int i = 1; i < a.size(); i += 2) {
      if (i + 1 >= a.size()) {
        throw new FinanceException("Option " + a.get(i) + " needs a value");
      }
      String value = a.get(i + 1);
      switch (a.get(i)) {
        case "--cat":
          for (String c : value.split(",")) {
            if (!c.trim().isEmpty()) {
              categories.add(c.trim());
            }
          }
          break;
        case "--from":
          from = date(value);
          break;
        case "--to":
          to = date(value);
          break;
        default:
          throw new FinanceException("Unknown option " + a.get(i)
              + ". Usage: report [--cat a,b] [--from yyyy-MM-dd] [--to yyyy-MM-dd] [--file path]");
      }
    }
    return ReportFormatter.report(wallets.report(u, categories, from, to));
  }

  private String importSnapshot(String payload) {
    String u = requireUser();
    if (payload == null || payload.trim().isEmpty()) {
      throw new FinanceException("Usage: import <file.json>");
    }
    wallets.replaceWallet(WalletJson.fromText(u, payload));
    return "Wallet replaced from the snapshot. " + balanceLine(u);
  }

  private String balanceLine(String u) {
    return "Balance: " + Money.format(wallets.balance(u))
        + " (" + wallets.history(u).size() + " operations)";
  }

  private static String alerts(List<String> alerts) {
    StringBuilder sb = new StringBuilder();
    for (String a : alerts) {
      sb.append("\n[ALERT] ").append(a);
    }
    return sb.toString();
  }

  private static void need(List<String> a, int n, String usage) {
    if (a.size() < n) {
      throw new FinanceException("Usage: " + usage);
    }
    if (a.size() > n) {
      throw new FinanceException("Too many arguments. Usage: " + usage);
    }
  }

  private String requireUser() {
    if (user == null) {
      throw new FinanceException("Please log in first: login <login> <password>");
    }
    return user;
  }

  private static BigDecimal amount(String s) {
    try {
      return new BigDecimal(s);
    } catch (NumberFormatException e) {
      throw new FinanceException("Amount must be a number, e.g. 1500 or 99.90");
    }
  }

  private static LocalDate date(String s) {
    try {
      return LocalDate.parse(s);
    } catch (DateTimeParseException e) {
      throw new FinanceException("Date must look like 2025-03-31");
    }
  }
}
