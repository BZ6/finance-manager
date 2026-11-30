package fmanager.client;

import fmanager.common.Tokenizer;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TerminalClient {
  private final ApiClient api;
  private String token;
  private boolean finished;

  public TerminalClient(ApiClient api) {
    this.api = api;
  }

  public void start() {
    token = api.openSession();
  }

  public boolean isFinished() { return finished; }

  public void run(BufferedReader in, PrintStream out) throws IOException {
    out.println("Personal finance manager (client). Type help for the list of commands.");
    out.print("> ");
    String line;
    while (!finished && (line = in.readLine()) != null) {
      String answer = execute(line);
      if (!answer.isEmpty()) {
        out.println(answer);
      }
      if (!finished) {
        out.print("> ");
      }
    }
    if (!finished) {
      out.println(execute("exit"));
    }
  }

  public String execute(String line) {
    try {
      return dispatch(line);
    } catch (ApiException e) {
      if (e.getMessage().startsWith("Session expired")) {
        try {
          token = api.openSession();
        } catch (ApiException ignored) {
          // server is gone: the next command will report it
        }
        return "Error: the server was restarted, your session was reset. Please log in again.";
      }
      return "Error: " + e.getMessage();
    } catch (IllegalArgumentException e) {
      return "Error: " + e.getMessage();
    }
  }

  private String dispatch(String line) {
    List<String> t = Tokenizer.tokenize(line);
    if (t.isEmpty()) {
      return "";
    }
    switch (t.get(0).toLowerCase(Locale.ROOT)) {
      case "report":
        return report(line, t);
      case "export":
        return export(t);
      case "import":
        return importFile(t);
      default:
        return call(line, null).output;
    }
  }

  private String report(String line, List<String> t) {
    int i = t.indexOf("--file");
    if (i < 0) {
      return call(line, null).output;
    }
    if (i + 1 >= t.size()) {
      throw new IllegalArgumentException("Option --file needs a value");
    }
    String file = t.get(i + 1);
    List<String> rest = new ArrayList<>(t);
    rest.remove(i + 1);
    rest.remove(i);
    ApiClient.Reply r = call(Tokenizer.join(rest), null);
    if (!r.ok) {
      return r.output;
    }
    writeLocal(file, r.output);
    return "Report saved to " + file;
  }

  private String export(List<String> t) {
    if (t.size() != 2 || !t.get(1).toLowerCase(Locale.ROOT).endsWith(".json")) {
      throw new IllegalArgumentException("Usage: export <file.json>");
    }
    ApiClient.Reply r = call("export", null);
    if (!r.ok) {
      return r.output;
    }
    writeLocal(t.get(1), r.output);
    return "Exported to " + t.get(1);
  }

  private String importFile(List<String> t) {
    if (t.size() != 2 || !t.get(1).toLowerCase(Locale.ROOT).endsWith(".json")) {
      throw new IllegalArgumentException("Usage: import <file.json>");
    }
    Path path = Paths.get(t.get(1));
    if (!Files.isRegularFile(path)) {
      throw new IllegalArgumentException("File not found: " + t.get(1));
    }
    try {
      return call("import", new String(Files.readAllBytes(path), StandardCharsets.UTF_8)).output;
    } catch (IOException e) {
      throw new IllegalArgumentException("Cannot read file " + t.get(1) + ": " + e.getMessage());
    }
  }

  private ApiClient.Reply call(String line, String payload) {
    ApiClient.Reply r = api.exec(token, line, payload);
    if (r.finished) {
      finished = true;
    }
    return r;
  }

  private static void writeLocal(String file, String text) {
    try {
      Path path = Paths.get(file).toAbsolutePath();
      Files.createDirectories(path.getParent());
      Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new IllegalArgumentException("Cannot write file " + file + ": " + e.getMessage());
    }
  }
}
