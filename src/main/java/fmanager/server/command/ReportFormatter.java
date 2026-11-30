package fmanager.server.command;

import fmanager.core.Money;
import fmanager.core.model.Report;
import fmanager.core.model.Transaction;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

final class ReportFormatter {
  private ReportFormatter() { }

  static String report(Report r) {
    StringBuilder sb = new StringBuilder();
    for (String m : r.missingCategories) {
      sb.append("Category not found: ").append(m).append('\n');
    }
    if (r.operations == 0 && r.budgets.isEmpty()) {
      return sb.append("No data for the selected filter").toString();
    }
    sb.append("Total income: ").append(Money.format(r.totalIncome)).append('\n');
    section(sb, "Income by category:", r.incomeByCategory);
    sb.append("Total expenses: ").append(Money.format(r.totalExpense)).append('\n');
    section(sb, "Expenses by category:", r.expenseByCategory);
    if (!r.budgets.isEmpty()) {
      sb.append("Budgets by category:\n");
      for (Report.BudgetLine b : r.budgets) {
        sb.append("  ").append(b.category).append(": budget ").append(Money.format(b.budget))
            .append(", remaining ").append(Money.format(b.remaining)).append('\n');
      }
    }
    return sb.toString().trim();
  }

  static String history(List<Transaction> list) {
    if (list.isEmpty()) {
      return "No operations yet";
    }
    StringBuilder sb = new StringBuilder(
        String.format("%-12s%-9s%-26s%14s%n", "Date", "Type", "Category", "Amount"));
    for (Transaction t : list) {
      sb.append(String.format("%-12s%-9s%-26s%14s%n", t.getDate(), t.getType(),
          t.getCategory(), Money.format(t.getAmount())));
    }
    return sb.toString().trim();
  }

  private static void section(StringBuilder sb, String title, Map<String, BigDecimal> map) {
    if (map.isEmpty()) {
      return;
    }
    sb.append(title).append('\n');
    for (Map.Entry<String, BigDecimal> e : map.entrySet()) {
      sb.append("  ").append(e.getKey()).append(": ").append(Money.format(e.getValue())).append('\n');
    }
  }
}
