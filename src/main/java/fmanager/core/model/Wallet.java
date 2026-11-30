package fmanager.core.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public class Wallet {
  private final String owner;
  private final List<Transaction> transactions = new ArrayList<>();
  private final Map<String, BigDecimal> budgets = new LinkedHashMap<>();

  public Wallet(String owner) {
    this.owner = owner;
  }

  public String getOwner() { return owner; }

  public List<Transaction> getTransactions() { return Collections.unmodifiableList(transactions); }

  public Map<String, BigDecimal> getBudgets() { return Collections.unmodifiableMap(budgets); }

  public void add(Transaction t) { transactions.add(t); }

  public void setBudget(String category, BigDecimal limit) { budgets.put(category, limit); }

  public boolean removeBudget(String category) { return budgets.remove(category) != null; }

  public Optional<String> findCategory(String name) {
    for (Transaction t : transactions) {
      if (t.getCategory().equalsIgnoreCase(name)) {
        return Optional.of(t.getCategory());
      }
    }
    for (String c : budgets.keySet()) {
      if (c.equalsIgnoreCase(name)) {
        return Optional.of(c);
      }
    }
    return Optional.empty();
  }

  public void renameCategory(String from, String to) {
    for (int i = 0; i < transactions.size(); i++) {
      Transaction t = transactions.get(i);
      if (t.getCategory().equals(from)) {
        transactions.set(i, new Transaction(t.getType(), to, t.getAmount(), t.getDate()));
      }
    }
    BigDecimal budget = budgets.remove(from);
    if (budget != null) {
      budgets.put(to, budget);
    }
  }

  public BigDecimal sum(TransactionType type, Predicate<Transaction> filter) {
    BigDecimal total = BigDecimal.ZERO;
    for (Transaction t : transactions) {
      if (t.getType() == type && filter.test(t)) {
        total = total.add(t.getAmount());
      }
    }
    return total;
  }

  public BigDecimal balance() {
    return sum(TransactionType.INCOME, t -> true).subtract(sum(TransactionType.EXPENSE, t -> true));
  }
}
