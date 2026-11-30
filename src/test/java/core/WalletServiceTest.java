package fmanager.core;

import static org.junit.jupiter.api.Assertions.*;

import fmanager.core.model.Report;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WalletServiceTest {
  Fakes.TestClock clock;
  WalletService svc;

  static BigDecimal d(String s) { return new BigDecimal(s); }

  static void eq(String expected, BigDecimal actual) {
    assertEquals(0, new BigDecimal(expected).compareTo(actual), "expected " + expected + " got " + actual);
  }

  static boolean any(List<String> alerts, String part) {
    return alerts.stream().anyMatch(a -> a.contains(part));
  }

  @BeforeEach
  void setUp() {
    clock = new Fakes.TestClock(LocalDate.of(2025, 3, 1));
    svc = new WalletService(new Fakes.Wallets(), clock, 80);
  }

  @Test void exampleScenarioFromTheTask() {
    svc.addIncome("alice", "Salary", d("20000"));
    svc.addIncome("alice", "Salary", d("40000"));
    svc.addIncome("alice", "Bonus", d("3000"));
    svc.addExpense("alice", "Food", d("300"));
    svc.addExpense("alice", "Food", d("500"));
    svc.addExpense("alice", "Entertainment", d("3000"));
    svc.addExpense("alice", "Utilities", d("3000"));
    svc.addExpense("alice", "Taxi", d("1500"));
    svc.setBudget("alice", "Food", d("4000"));
    svc.setBudget("alice", "Entertainment", d("3000"));
    svc.setBudget("alice", "Utilities", d("2500"));

    Report r = svc.report("alice", null, null, null);
    eq("63000", r.totalIncome);
    eq("8300", r.totalExpense);
    eq("60000", r.incomeByCategory.get("Salary"));
    eq("3200", r.budgets.get(0).remaining);
    eq("0", r.budgets.get(1).remaining);
    eq("-500", r.budgets.get(2).remaining);
    eq("54700", svc.balance("alice"));
  }

  @Test void budgetAlertsAtThresholdAndWhenExceeded() {
    svc.addIncome("alice", "Salary", d("10000"));
    svc.setBudget("alice", "Food", d("1000"));
    assertTrue(svc.addExpense("alice", "Food", d("500")).isEmpty());
    assertTrue(any(svc.addExpense("alice", "food", d("350")), "Warning"));
    assertTrue(any(svc.addExpense("alice", "Food", d("200")), "Budget exceeded"));
  }

  @Test void alertsOnOverspendAndZeroBalance() {
    svc.addIncome("alice", "Salary", d("100"));
    assertTrue(any(svc.addExpense("alice", "Food", d("150")), "Expenses exceed income"));
    svc.addIncome("bob", "Salary", d("100"));
    assertTrue(any(svc.addExpense("bob", "Food", d("100")), "Balance is zero"));
  }

  @Test void rejectsInvalidAmountsAndCategories() {
    for (String bad : new String[] {"0", "-5", "1.234", "9999999999999"}) {
      assertThrows(FinanceException.class, () -> svc.addIncome("alice", "Salary", d(bad)), bad);
    }
    assertThrows(FinanceException.class, () -> svc.addExpense("alice", "  ", d("10")));
    assertThrows(FinanceException.class, () -> svc.addExpense("alice", "x".repeat(51), d("10")));
  }

  @Test void reportBySeveralCategoriesReportsUnknownOnes() {
    svc.addExpense("alice", "Food", d("100"));
    svc.addExpense("alice", "Taxi", d("50"));
    svc.addExpense("alice", "Games", d("70"));
    Report r = svc.report("alice", Arrays.asList("food", "TAXI", "Nothing"), null, null);
    eq("150", r.totalExpense);
    assertEquals(Collections.singletonList("Nothing"), r.missingCategories);
  }

  @Test void reportCanBeFilteredByPeriod() {
    svc.addExpense("alice", "Food", d("100"));
    clock.date = LocalDate.of(2025, 3, 20);
    svc.addExpense("alice", "Food", d("40"));
    eq("40", svc.report("alice", null, LocalDate.of(2025, 3, 10), null).totalExpense);
    eq("100", svc.report("alice", null, null, LocalDate.of(2025, 3, 10)).totalExpense);
    assertEquals(0, svc.report("alice", null, LocalDate.of(2026, 1, 1), null).operations);
    assertThrows(FinanceException.class,
        () -> svc.report("alice", null, LocalDate.of(2025, 5, 1), LocalDate.of(2025, 4, 1)));
  }

  @Test void categoriesCanBeRenamedTogetherWithBudgets() {
    svc.addExpense("alice", "Food", d("100"));
    svc.setBudget("alice", "Food", d("500"));
    svc.renameCategory("alice", "food", "Groceries");
    Report r = svc.report("alice", null, null, null);
    eq("100", r.expenseByCategory.get("Groceries"));
    assertEquals("Groceries", r.budgets.get(0).category);
    assertThrows(FinanceException.class, () -> svc.renameCategory("alice", "Missing", "X"));
    svc.addExpense("alice", "Taxi", d("10"));
    assertThrows(FinanceException.class, () -> svc.renameCategory("alice", "Taxi", "groceries"));
  }

  @Test void budgetCanBeEditedAndRemoved() {
    svc.addExpense("alice", "Food", d("600"));
    assertTrue(any(svc.setBudget("alice", "Food", d("500")), "exceeded"));
    assertTrue(svc.setBudget("alice", "Food", d("5000")).isEmpty());
    svc.removeBudget("alice", "Food");
    assertThrows(FinanceException.class, () -> svc.removeBudget("alice", "Food"));
    assertThrows(FinanceException.class, () -> svc.setBudget("alice", "Food", d("-1")));
  }

  @Test void walletsAreIsolatedBetweenUsers() {
    svc.addIncome("alice", "Salary", d("100"));
    assertTrue(svc.history("bob").isEmpty());
  }
}
