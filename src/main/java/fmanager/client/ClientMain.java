package fmanager.client;

import fmanager.common.Settings;
import java.io.BufferedReader;
import java.io.InputStreamReader;

public class ClientMain {
  public static void main(String[] args) throws Exception {
    TerminalClient client = new TerminalClient(new ApiClient(new Settings().text("server.url")));
    try {
      client.start();
    } catch (ApiException e) {
      System.err.println("Error: " + e.getMessage() + ". Is the server running?");
      System.exit(1);
    }
    client.run(new BufferedReader(new InputStreamReader(System.in)), System.out);
  }
}
