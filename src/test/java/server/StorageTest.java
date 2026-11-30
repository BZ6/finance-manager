package fmanager.server;

import static org.junit.jupiter.api.Assertions.*;

import fmanager.core.AuthService;
import fmanager.core.FinanceException;
import fmanager.core.model.Transaction;
import fmanager.core.model.TransactionType;
import fmanager.core.model.Wallet;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import fmanager.server.storage.FileWalletRepository;
import fmanager.server.storage.JsonUserRepository;
import fmanager.server.storage.WalletJson;

class StorageTest {
  @TempDir Path dir;

  static Wallet sample() {
    Wallet w = new Wallet("alice");
    w.add(new Transaction(TransactionType.INCOME, "Salary", new BigDecimal("1000.50"), LocalDate.of(2025, 3, 1)));
    w.add(new Transaction(TransactionType.EXPENSE, "Food \"fresh\"", new BigDecimal("99.90"), LocalDate.of(2025, 3, 2)));
    w.setBudget("Food \"fresh\"", new BigDecimal("500.00"));
    return w;
  }

  @Test void walletSurvivesSaveAndLoadWithNewRepository() {
    new FileWalletRepository(dir).save(sample());
    Wallet loaded = new FileWalletRepository(dir).get("alice");
    assertEquals(2, loaded.getTransactions().size());
    assertEquals("Food \"fresh\"", loaded.getTransactions().get(1).getCategory());
    assertEquals(0, new BigDecimal("500.00").compareTo(loaded.getBudgets().get("Food \"fresh\"")));
    assertEquals(0, new BigDecimal("900.60").compareTo(loaded.balance()));
  }

  @Test void missingWalletFileGivesEmptyWallet() {
    assertTrue(new FileWalletRepository(dir).get("newbie").getTransactions().isEmpty());
  }

  @Test void corruptedWalletFileFailsClearly() throws Exception {
    Files.write(dir.resolve("alice.json"), "{broken".getBytes(StandardCharsets.UTF_8));
    assertThrows(FinanceException.class, () -> new FileWalletRepository(dir).get("alice"));
  }

  @Test void usersArePersisted() {
    new AuthService(new JsonUserRepository(dir.resolve("users.json")), 6).register("alice", "secret1");
    AuthService again = new AuthService(new JsonUserRepository(dir.resolve("users.json")), 6);
    assertEquals("alice", again.login("alice", "secret1"));
  }

  @Test void snapshotCanBeImportedBackForAnotherOwner() {
    Wallet back = WalletJson.fromText("bob", WalletJson.toText(sample()));
    assertEquals("bob", back.getOwner());
    assertEquals(2, back.getTransactions().size());
    assertEquals(1, back.getBudgets().size());
  }

  @Test void invalidSnapshotIsRejected() {
    String negative = "{\"transactions\":[{\"type\":\"INCOME\",\"category\":\"A\","
        + "\"amount\":\"-5\",\"date\":\"2025-01-01\"}],\"budgets\":{}}";
    assertThrows(FinanceException.class, () -> WalletJson.fromText("alice", negative));
    assertThrows(FinanceException.class, () -> WalletJson.fromText("alice", "not json"));
    assertThrows(FinanceException.class, () -> WalletJson.fromText("alice", "{}"));
  }
}
