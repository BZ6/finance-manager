package fmanager.server.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fmanager.core.FinanceException;
import fmanager.core.model.Transaction;
import fmanager.core.model.TransactionType;
import fmanager.core.model.Wallet;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Map;

public final class WalletJson {
  private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

  private WalletJson() { }

  public static String toText(Wallet w) {
    JsonArray ops = new JsonArray();
    for (Transaction t : w.getTransactions()) {
      JsonObject o = new JsonObject();
      o.addProperty("type", t.getType().name());
      o.addProperty("category", t.getCategory());
      o.addProperty("amount", t.getAmount().toPlainString());
      o.addProperty("date", t.getDate().toString());
      ops.add(o);
    }
    JsonObject budgets = new JsonObject();
    for (Map.Entry<String, BigDecimal> e : w.getBudgets().entrySet()) {
      budgets.addProperty(e.getKey(), e.getValue().toPlainString());
    }
    JsonObject root = new JsonObject();
    root.add("transactions", ops);
    root.add("budgets", budgets);
    return GSON.toJson(root);
  }

  public static Wallet fromText(String owner, String text) {
    try {
      JsonObject root = JsonParser.parseString(text).getAsJsonObject();
      Wallet w = new Wallet(owner);
      for (JsonElement e : root.getAsJsonArray("transactions")) {
        JsonObject o = e.getAsJsonObject();
        w.add(new Transaction(TransactionType.valueOf(o.get("type").getAsString()),
            category(o.get("category").getAsString()), amount(o.get("amount").getAsString()),
            LocalDate.parse(o.get("date").getAsString())));
      }
      for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("budgets").entrySet()) {
        w.setBudget(category(e.getKey()), amount(e.getValue().getAsString()));
      }
      return w;
    } catch (RuntimeException e) {
      throw new FinanceException("Invalid wallet data: expected a wallet JSON snapshot");
    }
  }

  private static BigDecimal amount(String s) {
    BigDecimal v = new BigDecimal(s);
    if (v.signum() <= 0) {
      throw new IllegalArgumentException("amount must be positive");
    }
    return v.setScale(2, RoundingMode.HALF_UP);
  }

  private static String category(String s) {
    if (s.trim().isEmpty()) {
      throw new IllegalArgumentException("empty category");
    }
    return s;
  }
}
