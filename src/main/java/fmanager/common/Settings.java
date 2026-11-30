package fmanager.common;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Settings {
  private static final String FILE = "config.properties";
  private final Properties props = new Properties();

  public Settings() {
    Path external = Path.of(FILE);
    try (InputStream in = Files.exists(external)
        ? Files.newInputStream(external)
        : Settings.class.getResourceAsStream("/" + FILE)) {
      if (in == null) {
        throw new IllegalStateException(FILE + " not found");
      }
      props.load(in);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to read " + FILE, e);
    }
  }

  public String text(String key) {
    String v = props.getProperty(key);
    if (v == null) {
      throw new IllegalStateException("Missing config key: " + key);
    }
    return v.trim();
  }

  public int number(String key) {
    try {
      return Integer.parseInt(text(key));
    } catch (NumberFormatException e) {
      throw new IllegalStateException("Config key " + key + " must be a number");
    }
  }
}
