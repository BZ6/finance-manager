package fmanager.core.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class Transaction {
  private final TransactionType type;
  private final String category;
  private final BigDecimal amount;
  private final LocalDate date;

  public Transaction(TransactionType type, String category, BigDecimal amount, LocalDate date) {
    this.type = type;
    this.category = category;
    this.amount = amount;
    this.date = date;
  }

  public TransactionType getType() { return type; }
  public String getCategory() { return category; }
  public BigDecimal getAmount() { return amount; }
  public LocalDate getDate() { return date; }
}
