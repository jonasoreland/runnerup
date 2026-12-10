package org.runnerup.export;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class EndurainSynchronizerTest {

  @Test
  public void normalizeUrlAddsHttpsWithoutScheme() {
    assertEquals("https://endurain.example", EndurainSynchronizer.normalizeUrl("endurain.example"));
    assertEquals(
        "https://endurain.example:8080",
        EndurainSynchronizer.normalizeUrl(" endurain.example:8080/ "));
  }

  @Test
  public void normalizeUrlKeepsGivenScheme() {
    assertEquals(
        "https://endurain.example", EndurainSynchronizer.normalizeUrl("https://endurain.example/"));
    assertEquals(
        "http://192.0.2.1:8080", EndurainSynchronizer.normalizeUrl("http://192.0.2.1:8080"));
  }

  @Test
  public void normalizeUrlEmpty() {
    assertNull(EndurainSynchronizer.normalizeUrl(null));
    assertNull(EndurainSynchronizer.normalizeUrl(" / "));
  }
}
