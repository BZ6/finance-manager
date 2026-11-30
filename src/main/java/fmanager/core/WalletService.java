package fmanager.core;

import fmanager.core.model.Report;
import fmanager.core.model.Transaction;
import fmanager.core.model.TransactionType;
import fmanager.core.model.Wallet;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

public class WalletService {
  private static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000000000");

  private final WalletRepository wallets;
  private final Clock clock;
  private final int warningPercent;

  public WalletService(WalletRepository wallets, Clock clock, int warningPercent) {
    this.wallets = wallets;
    this.clock = clock;
    this.warningPercent = warningPercent;
  }

  public void addIncome(String login, String category, BigDecimal amount) {
    Wallet w = wallets.get(login);
    BigDecimal value = checkAmount(amount);
    String cat = canonical(w, category);
    w.add(new Transaction(TransactionType.INCOME, cat, value, LocalDate.now(clock)));
  }

  public List<String> addExpense(String login, String category, BigDecimal amount) {
    Wallet w = wallets.get(login);
    BigDecimal value = checkAmount(amount);
    String cat = canonical(w, category);
    w.add(new Transaction(TransactionType.EXPENSE, cat, value, LocalDate.now(clock)));
    List<String> alerts = budgetAlerts(w, cat);
    BigDecimal income = w.sum(TransactionType.INCOME, t -> true);
    BigDecimal expenses = w.sum(TransactionType.EXPENSE, t -> true);
    if (expenses.compareTo(income) > 0) {
      alerts.add("Expenses exceed income: " + Money.format(expenses) + " > " + Money.format(income));
    } else if (w.balance().signum() == 0) {
      alerts.add("Balance is zero");
    }
    return alerts;
  }

  public List<String> setBudget(String login, String category, BigDecimal limit) {
    Wallet w = wallets.get(login);
    BigDecimal value = checkAmount(limit);
    String cat = canonical(w, category);
    w.setBudget(cat, value);
    return budgetAlerts(w, cat);
  }

  public void removeBudget(String login, String category) {
    Wallet w = wallets.get(login);
    String cat = canonical(w, category);
    if (!w.removeBudget(cat)) {
      throw new FinanceException("No budget is set for category '" + cat + "'");
    }
  }

  public void renameCategory(String login, String from, String to) {
    Wallet w = wallets.get(login);
    String oldName = w.findCategory(checkCategory(from))
        .orElseThrow(() -> new FinanceException("Category not found: " + from));
    String newName = checkCategory(to);
    Optional<String> existing = w.findCategory(newName);
    if (existing.isPresent() && !existing.get().equals(oldName)) {
      throw new FinanceException("Category '" + existing.get() + "' already exists");
    }
    w.renameCategory(oldName, newName);
  }

  public BigDecimal balance(String login) { return wallets.get(login).balance(); }

  public List<Transaction> history(String login) { return wallets.get(login).getTransactions(); }

  public Wallet wallet(String login) { return wallets.get(login); }

  public void save(String login) { wallets.save(wallets.get(login)); }

  public void replaceWallet(Wallet imported) { wallets.save(imported); }

  public Report report(String login, Collection<String> categories, LocalDate from, LocalDate to) {
    if (from != null && to != null && from.isAfter(to)) {
      throw new FinanceException("Start date is after end date");
    }
    Wallet w = wallets.get(login);
    Set<String> selected = null;
    List<String> missing = new ArrayList<>();
    if (categories != null && !categories.isEmpty()) {
      selected = new LinkedHashSet<>();
      for (String c : categories) {
        Optional<String> found = w.findCategory(c);
        if (found.isPresent()) {
          selected.add(found.get());
        } else {
          missing.add(c);
        }
      }
    }
    final Set<String> sel = selected;
    Predicate<Transaction> filter = t ->
        (from == null || !t.getDate().isBefore(from))
        && (to == null || !t.getDate().isAfter(to))
        && (sel == null || sel.contains(t.getCategory()));

    Map<String, BigDecimal> income = new LinkedHashMap<>();
    Map<String, BigDecimal> expense = new LinkedHashMap<>();
    int operations = 0;
    for (Transaction t : w.getTransactions()) {
      if (filter.test(t)) {
        operations++;
        (t.getType() == TransactionType.INCOME ? income : expense)
            .merge(t.getCategory(), t.getAmount(), BigDecimal::add);
      }
    }
    List<Report.BudgetLine> lines = new ArrayList<>();
    for (Map.Entry<String, BigDecimal> b : w.getBudgets().entrySet()) {
      if (sel == null || sel.contains(b.getKey())) {
        BigDecimal spent = w.sum(TransactionType.EXPENSE,
            t -> filter.test(t) && t.getCategory().equals(b.getKey()));
        lines.add(new Report.BudgetLine(b.getKey(), b.getValue(), spent));
      }
    }
    return new Report(total(income), total(expense), income, expense, lines, missing, operations);
  }

  private List<String> budgetAlerts(Wallet w, String category) {
    List<String> alerts = new ArrayList<>();
    BigDecimal limit = w.getBudgets().get(category);
    if (limit == null) {
      return alerts;
    }
    BigDecimal spent = w.sum(TransactionType.EXPENSE, t -> t.getCategory().equals(category));
    if (spent.compareTo(limit) > 0) {
      alerts.add("Budget exceeded for '" + category + "': spent " + Money.format(spent) + " of "
          + Money.format(limit) + " (over by " + Money.format(spent.subtract(limit)) + ")");
    } else if (spent.multiply(BigDecimal.valueOf(100))
        .compareTo(limit.multiply(BigDecimal.valueOf(warningPercent))) >= 0) {
      alerts.add("Warning: " + warningPercent + "% of the budget for '" + category
          + "' is used (" + Money.format(spent) + " of " + Money.format(limit) + ")");
    }
    return alerts;
  }

  private static String canonical(Wallet w, String category) {
    String c = checkCategory(category);
    return w.findCategory(c).orElse(c);
  }

  private static BigDecimal total(Map<String, BigDecimal> map) {
    BigDecimal t = BigDecimal.ZERO;
    for (BigDecimal v : map.values()) {
      t = t.add(v);
    }
    return t;
  }

  private static BigDecimal checkAmount(BigDecimal amount) {
    if (amount == null || amount.signum() <= 0) {
      throw new FinanceException("Amount must be greater than zero");
    }
    if (amount.stripTrailingZeros().scale() > 2) {
      throw new FinanceException("Amount may have at most 2 decimal places");
    }
    if (amount.compareTo(MAX_AMOUNT) > 0) {
      throw new FinanceException("Amount is too large");
    }
    return amount.setScale(2);
  }

  private static String checkCategory(String category) {
    String c = category == null ? "" : category.trim();
    if (c.isEmpty()) {
      throw new FinanceException("Category must not be empty");
    }
    if (c.length() > 50) {
      throw new FinanceException("Category name is too long (max 50 characters)");
    }
    return c;
  }
}
