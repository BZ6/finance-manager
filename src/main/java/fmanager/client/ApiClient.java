package fmanager.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class ApiClient {
  public static final class Reply {
    public final String output;
    public final boolean ok;
    public final boolean finished;

    Reply(String output, boolean ok, boolean finished) {
      this.output = output;
      this.ok = ok;
      this.finished = finished;
    }
  }

  private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(5)).build();
  private final String baseUrl;

  public ApiClient(String baseUrl) {
    this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
  }

  public String openSession() {
    return post("/session", new JsonObject()).get("token").getAsString();
  }

  public Reply exec(String token, String line, String payload) {
    JsonObject body = new JsonObject();
    body.addProperty("token", token);
    body.addProperty("line", line);
    if (payload != null) {
      body.addProperty("payload", payload);
    }
    JsonObject r = post("/exec", body);
    return new Reply(r.get("output").getAsString(), r.get("ok").getAsBoolean(),
        r.get("finished").getAsBoolean());
  }

  private JsonObject post(String path, JsonObject body) {
    HttpResponse<String> response;
    try {
      HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
          .timeout(Duration.ofSeconds(15))
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
          .build();
      response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new ApiException("Cannot reach the server at " + baseUrl);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new ApiException("Request interrupted");
    } catch (IllegalArgumentException e) {
      throw new ApiException("Invalid server URL: " + baseUrl);
    }
    JsonObject parsed;
    try {
      parsed = JsonParser.parseString(response.body()).getAsJsonObject();
    } catch (RuntimeException e) {
      throw new ApiException("Unexpected response from the server");
    }
    if (response.statusCode() != 200) {
      throw new ApiException(parsed.has("error")
          ? parsed.get("error").getAsString() : "Server error " + response.statusCode());
    }
    return parsed;
  }
}
