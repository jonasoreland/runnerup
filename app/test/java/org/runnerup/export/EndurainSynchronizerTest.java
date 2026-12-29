package org.runnerup.export;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.TimeZone;
import org.junit.Test;
import org.runnerup.workout.Sport;

public class EndurainSynchronizerTest {

  private static final TimeZone UTC = TimeZone.getTimeZone("UTC");

  // 2026-12-10T00:00:00Z
  private static final long MIDNIGHT_UTC = 1796860800L;

  private static long atHour(int hour) {
    return MIDNIGHT_UTC + hour * 3600L;
  }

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

  @Test
  public void retryKeyDependsOnTheFailedJob() {
    assertEquals("runnerup-7-AB-job1", EndurainSynchronizer.retryKey("runnerup-7-AB", "job1"));
    assertEquals(
        EndurainSynchronizer.retryKey("runnerup-7-AB", "job1"),
        EndurainSynchronizer.retryKey("runnerup-7-AB", "job1"));
  }

  @Test
  public void importJobFinishes() {
    assertTrue(EndurainSynchronizer.isFinished("succeeded"));
    assertTrue(EndurainSynchronizer.isFinished("failed"));
    assertFalse(EndurainSynchronizer.isFinished("queued"));
    assertFalse(EndurainSynchronizer.isFinished("running"));
    assertFalse(EndurainSynchronizer.isFinished(""));
  }

  @Test
  public void timeOfDayBoundaries() {
    assertEquals("Night", EndurainSynchronizer.timeOfDay(4));
    assertEquals("Morning", EndurainSynchronizer.timeOfDay(5));
    assertEquals("Morning", EndurainSynchronizer.timeOfDay(11));
    assertEquals("Afternoon", EndurainSynchronizer.timeOfDay(12));
    assertEquals("Afternoon", EndurainSynchronizer.timeOfDay(16));
    assertEquals("Evening", EndurainSynchronizer.timeOfDay(17));
    assertEquals("Evening", EndurainSynchronizer.timeOfDay(20));
    assertEquals("Night", EndurainSynchronizer.timeOfDay(21));
    assertEquals("Night", EndurainSynchronizer.timeOfDay(0));
  }

  @Test
  public void activityNameSportsAndFallback() {
    assertEquals("Morning Run", EndurainSynchronizer.activityName(Sport.RUNNING, atHour(7), UTC));
    assertEquals(
        "Evening Treadmill Run",
        EndurainSynchronizer.activityName(Sport.TREADMILL, atHour(19), UTC));
    assertEquals(
        "Afternoon Ride", EndurainSynchronizer.activityName(Sport.BIKING, atHour(14), UTC));
    assertEquals(
        "Night Indoor Ride",
        EndurainSynchronizer.activityName(Sport.STATIONARY_BIKE, atHour(22), UTC));
    assertEquals("Morning Walk", EndurainSynchronizer.activityName(Sport.WALKING, atHour(9), UTC));
    assertEquals(
        "Afternoon Orienteering",
        EndurainSynchronizer.activityName(Sport.ORIENTEERING, atHour(13), UTC));
    assertEquals(
        "Evening Gym Workout", EndurainSynchronizer.activityName(Sport.GYM, atHour(18), UTC));
    assertEquals(
        "Evening Workout", EndurainSynchronizer.activityName(Sport.OTHER, atHour(18), UTC));
    assertEquals("Evening Workout", EndurainSynchronizer.activityName(null, atHour(18), UTC));
  }

  @Test
  public void activityNameUsesTheGivenTimeZone() {
    // 20:49 UTC is 21:49 in Amsterdam in winter: evening in UTC, night locally.
    long start = MIDNIGHT_UTC + 20 * 3600L + 49 * 60L;
    assertEquals("Evening Run", EndurainSynchronizer.activityName(Sport.RUNNING, start, UTC));
    assertEquals(
        "Night Run",
        EndurainSynchronizer.activityName(
            Sport.RUNNING, start, TimeZone.getTimeZone("Europe/Amsterdam")));
  }
}
