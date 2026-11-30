package fmanager.core;

import java.math.BigDecimal;
import java.util.Locale;

public final class Money {
  private Money() { }

  public static String format(BigDecimal v) { return String.format(Locale.US, "%,.2f", v); }
}
