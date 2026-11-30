package fmanager.common;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class TokenizerTest {
  @Test void splitsByWhitespaceAndQuotes() {
    assertEquals(Arrays.asList("expense", "Public utilities", "300"),
        Tokenizer.tokenize("  expense \"Public utilities\"   300 "));
    assertTrue(Tokenizer.tokenize("   ").isEmpty());
  }

  @Test void unclosedQuoteFails() {
    assertThrows(IllegalArgumentException.class, () -> Tokenizer.tokenize("income \"A 5"));
  }

  @Test void joinQuotesTokensWithSpaces() {
    assertEquals("report --file \"my file.txt\"",
        Tokenizer.join(Arrays.asList("report", "--file", "my file.txt")));
  }
}
