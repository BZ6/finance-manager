package fmanager.server.http;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import fmanager.core.FinanceException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import fmanager.server.ServerLog;
import fmanager.server.command.CommandProcessor;
import fmanager.server.session.SessionManager;

public class HttpApi {
  private interface Action {
    Map<String, Object> run(JsonObject body);
  }

  private static final Gson GSON = new Gson();

  private final SessionManager sessions;
  private final HttpServer server;
  private final ExecutorService executor = Executors.newFixedThreadPool(4);

  public HttpApi(SessionManager sessions, String host, int port) throws IOException {
    this.sessions = sessions;
    this.server = HttpServer.create(new InetSocketAddress(host, port), 0);
    server.createContext("/session", ex -> handle(ex, body -> single("token", sessions.open())));
    server.createContext("/exec", ex -> handle(ex, this::exec));
    server.setExecutor(executor);
  }

  public void start() { server.start(); }

  public int port() { return server.getAddress().getPort(); }

  public void stop() {
    server.stop(0);
    executor.shutdownNow();
  }

  private Map<String, Object> exec(JsonObject body) {
    CommandProcessor.Result r = sessions.execute(
        text(body, "token", true), text(body, "line", true), text(body, "payload", false));
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("output", r.output);
    m.put("ok", r.ok);
    m.put("finished", r.finished);
    return m;
  }

  private void handle(HttpExchange ex, Action action) throws IOException {
    String path = ex.getRequestURI().getPath();
    int status = 200;
    Map<String, Object> result;
    try {
      if (!"POST".equals(ex.getRequestMethod())) {
        throw new FinanceException("Only POST is supported");
      }
      String raw = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      JsonObject body = raw.trim().isEmpty()
          ? new JsonObject() : JsonParser.parseString(raw).getAsJsonObject();
      result = action.run(body);
    } catch (FinanceException e) {
      status = 400;
      result = single("error", e.getMessage());
    } catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) {
      status = 400;
      result = single("error", "Malformed request");
    } catch (RuntimeException e) {
      status = 500;
      result = single("error", "Internal server error");
      ServerLog.error(path + " -> 500 " + e);
    }
    byte[] out = GSON.toJson(result).getBytes(StandardCharsets.UTF_8);
    ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
    ex.sendResponseHeaders(status, out.length);
    try (OutputStream os = ex.getResponseBody()) {
      os.write(out);
    }
  }

  private static String text(JsonObject body, String key, boolean required) {
    JsonElement e = body.get(key);
    if (e == null || e.isJsonNull()) {
      if (required) {
        throw new FinanceException("Missing field: " + key);
      }
      return null;
    }
    if (!e.isJsonPrimitive()) {
      throw new FinanceException("Field must be a string: " + key);
    }
    return e.getAsString();
  }

  private static Map<String, Object> single(String key, Object value) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put(key, value);
    return m;
  }
}
