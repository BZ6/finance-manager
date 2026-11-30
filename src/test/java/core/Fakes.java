package fmanager.core;

import fmanager.core.model.User;
import fmanager.core.model.Wallet;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

final class Fakes {
  private Fakes() { }

  static class Users implements UserRepository {
    final Map<String, User> map = new HashMap<>();
    @Override public Optional<User> find(String login) { return Optional.ofNullable(map.get(login)); }
    @Override public void save(User user) { map.put(user.getLogin(), user); }
  }

  static class Wallets implements WalletRepository {
    final Map<String, Wallet> map = new HashMap<>();
    @Override public Wallet get(String login) { return map.computeIfAbsent(login, Wallet::new); }
    @Override public void save(Wallet wallet) { map.put(wallet.getOwner(), wallet); }
  }

  static class TestClock extends Clock {
    LocalDate date;
    TestClock(LocalDate date) { this.date = date; }
    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return this; }
    @Override public Instant instant() { return date.atStartOfDay(ZoneOffset.UTC).toInstant(); }
  }
}
