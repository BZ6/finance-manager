package fmanager.core;

import fmanager.core.model.Wallet;

public interface WalletRepository {
  Wallet get(String login);
  void save(Wallet wallet);
}
