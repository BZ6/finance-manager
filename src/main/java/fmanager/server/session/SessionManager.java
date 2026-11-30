package fmanager.server.session;

import fmanager.core.FinanceException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import fmanager.server.ServerLog;
import fmanager.server.command.CommandProcessor;

public class SessionManager {
  private final Supplier<CommandProcessor> factory;
  private final Map<String, CommandProcessor> sessions = new HashMap<>();

  public SessionManager(Supplier<CommandProcessor> factory) {
    this.factory = factory;
  }

  public synchronized String open() {
    String token = UUID.randomUUID().toString();
    sessions.put(token, factory.get());
    ServerLog.info("session " + token.substring(0, 8) + ": opened");
    return token;
  }

  public synchronized CommandProcessor.Result execute(String token, String line, String payload) {
    CommandProcessor p = sessions.get(token);
    if (p == null) {
      throw new FinanceException("Session expired. Reconnect and log in again");
    }
    CommandProcessor.Result r = p.execute(line, payload);
    String verb = line.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
    ServerLog.info("session " + token.substring(0, 8) + ": " + verb + (r.ok ? "" : " (error)"));
    if (r.finished) {
      sessions.remove(token);
    }
    return r;
  }

  public synchronized void closeAll() {
    for (CommandProcessor p : sessions.values()) {
      try {
        p.close();
      } catch (RuntimeException e) {
        ServerLog.error("Failed to save a wallet: " + e.getMessage());
      }
    }
    sessions.clear();
  }
}
