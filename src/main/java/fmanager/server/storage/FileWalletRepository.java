package fmanager.server.storage;

import fmanager.core.FinanceException;
import fmanager.core.WalletRepository;
import fmanager.core.model.Wallet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class FileWalletRepository implements WalletRepository {
  private final Path dir;
  private final Map<String, Wallet> cache = new HashMap<>();

  public FileWalletRepository(Path dir) {
    this.dir = dir;
  }

  @Override public Wallet get(String login) {
    Wallet wallet = cache.get(login);
    if (wallet == null) {
      Path file = dir.resolve(login + ".json");
      try {
        wallet = Files.exists(file) ? WalletJson.fromText(login, FileUtil.read(file)) : new Wallet(login);
      } catch (FinanceException | IOException e) {
        throw new FinanceException("Wallet file " + file + " is corrupted or unreadable");
      }
      cache.put(login, wallet);
    }
    return wallet;
  }

  @Override public void save(Wallet wallet) {
    cache.put(wallet.getOwner(), wallet);
    FileUtil.write(dir.resolve(wallet.getOwner() + ".json"), WalletJson.toText(wallet));
  }
}
