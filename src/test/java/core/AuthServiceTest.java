package fmanager.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthServiceTest {
  Fakes.Users users;
  AuthService auth;

  @BeforeEach
  void setUp() {
    users = new Fakes.Users();
    auth = new AuthService(users, 6);
  }

  @Test void severalUsersRegisterAndLogIn() {
    auth.register("Alice", "secret1");
    auth.register("bob", "secret2");
    assertEquals("alice", auth.login("ALICE", "secret1"));
    assertEquals("bob", auth.login("bob", "secret2"));
    assertThrows(FinanceException.class, () -> auth.login("bob", "secret1"));
  }

  @Test void wrongPasswordAndUnknownUserGiveSameMessage() {
    auth.register("alice", "secret1");
    String wrong = assertThrows(FinanceException.class, () -> auth.login("alice", "nope!!")).getMessage();
    String unknown = assertThrows(FinanceException.class, () -> auth.login("ghost", "secret1")).getMessage();
    assertEquals(wrong, unknown);
  }

  @Test void duplicateLoginRejected() {
    auth.register("alice", "secret1");
    assertThrows(FinanceException.class, () -> auth.register("ALICE", "another1"));
  }

  @Test void invalidInputRejected() {
    for (String bad : new String[] {"", "ab", "bad login", "a/b"}) {
      assertThrows(FinanceException.class, () -> auth.register(bad, "secret1"), bad);
    }
    assertThrows(FinanceException.class, () -> auth.register("alice", "123"));
  }

  @Test void passwordIsNotStoredInPlainText() {
    auth.register("alice", "secret1");
    assertFalse(users.map.get("alice").getPasswordHash().contains("secret1"));
  }
}
