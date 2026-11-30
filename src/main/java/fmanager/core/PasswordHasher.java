package fmanager.core;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordHasher {
  private static final SecureRandom RANDOM = new SecureRandom();

  private PasswordHasher() { }

  public static String newSalt() {
    byte[] salt = new byte[16];
    RANDOM.nextBytes(salt);
    return Base64.getEncoder().encodeToString(salt);
  }

  public static String hash(String salt, String password) {
    try {
      PBEKeySpec spec = new PBEKeySpec(password.toCharArray(),
          Base64.getDecoder().decode(salt), 65536, 256);
      byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
          .generateSecret(spec).getEncoded();
      return Base64.getEncoder().encodeToString(key);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  public static boolean matches(String salt, String expectedHash, String password) {
    return MessageDigest.isEqual(hash(salt, password).getBytes(), expectedHash.getBytes());
  }
}
