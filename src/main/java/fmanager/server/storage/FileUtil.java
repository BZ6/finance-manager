package fmanager.server.storage;

import fmanager.core.FinanceException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

final class FileUtil {
  private FileUtil() { }

  static void write(Path file, String text) {
    try {
      Path abs = file.toAbsolutePath();
      Files.createDirectories(abs.getParent());
      Files.write(abs, text.getBytes(StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new FinanceException("Cannot write file " + file + ": " + e.getMessage());
    }
  }

  static String read(Path file) throws IOException {
    return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
  }
}
