package org.runnerup.export;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.runnerup.workout.Sport;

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

  @Test
  public void activityTypeUsesEndurainNames() {
    assertEquals("running", EndurainSynchronizer.activityType(Sport.RUNNING));
    assertEquals("running", EndurainSynchronizer.activityType(Sport.ORIENTEERING));
    assertEquals("walking", EndurainSynchronizer.activityType(Sport.WALKING));
    assertEquals("cycling", EndurainSynchronizer.activityType(Sport.BIKING));
    assertEquals("indoor_cycling", EndurainSynchronizer.activityType(Sport.STATIONARY_BIKE));
    assertEquals("treadmill", EndurainSynchronizer.activityType(Sport.TREADMILL));
    assertEquals("strength_training", EndurainSynchronizer.activityType(Sport.GYM));
    assertEquals("workout", EndurainSynchronizer.activityType(Sport.OTHER));
  }
}
