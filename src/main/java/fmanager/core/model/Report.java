package fmanager.core.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class Report {
  public static final class BudgetLine {
    public final String category;
    public final BigDecimal budget;
    public final BigDecimal remaining;

    public BudgetLine(String category, BigDecimal budget, BigDecimal spent) {
      this.category = category;
      this.budget = budget;
      this.remaining = budget.subtract(spent);
    }
  }

  public final BigDecimal totalIncome;
  public final BigDecimal totalExpense;
  public final Map<String, BigDecimal> incomeByCategory;
  public final Map<String, BigDecimal> expenseByCategory;
  public final List<BudgetLine> budgets;
  public final List<String> missingCategories;
  public final int operations;

  public Report(BigDecimal totalIncome, BigDecimal totalExpense,
      Map<String, BigDecimal> incomeByCategory, Map<String, BigDecimal> expenseByCategory,
      List<BudgetLine> budgets, List<String> missingCategories, int operations) {
    this.totalIncome = totalIncome;
    this.totalExpense = totalExpense;
    this.incomeByCategory = incomeByCategory;
    this.expenseByCategory = expenseByCategory;
    this.budgets = budgets;
    this.missingCategories = missingCategories;
    this.operations = operations;
  }
}
