package fmanager.core.model;

public final class User {
  private final String login;
  private final String salt;
  private final String passwordHash;

  public User(String login, String salt, String passwordHash) {
    this.login = login;
    this.salt = salt;
    this.passwordHash = passwordHash;
  }

  public String getLogin() { return login; }
  public String getSalt() { return salt; }
  public String getPasswordHash() { return passwordHash; }
}
