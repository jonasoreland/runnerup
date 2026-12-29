package org.runnerup.workout;

/*
 * Copyright (C) 2012 - 2014 jonas.oreland@gmail.com
 *  Created by @6notes
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.junit.Test;
import org.runnerup.R;
import org.runnerup.tracker.Tracker;
import org.runnerup.workout.feedback.RUTextToSpeech;

public class LapPaceTest {

  private static final double TOTAL_RUN_METERS = 3500;

  /** The app ticks every 500 ms. */
  private static final long TICK_MS = 500;

  private static final double TICK_S = TICK_MS / 1000.0;

  /** The app's default autolap and distance cue interval. */
  private static final double LAP_METERS = 1000;

  private static final double SPRINT_METERS = 100;

  @Test
  public void shouldGiveCorrectLapPace() {
    Tracker mockTracker = mock(Tracker.class);
    final Workout workout = new Workout();
    workout.setTracker(mockTracker);
    workout.steps.add(new Step());
    // Mock a run
    when(mockTracker.getDistance()).thenReturn(0.0);
    when(mockTracker.getTimeMs()).thenReturn(0L);
    workout.onStart(Scope.ACTIVITY, workout);
    when(mockTracker.getDistance()).thenReturn(1000.0);
    when(mockTracker.getTimeMs()).thenReturn(300_000L);
    // Assert that lap pace is equal to 5 min per km
    final double testLapPace = workout.get(Scope.LAP, Dimension.PACE);
    final double threeHundredSecsPer1000m = 300.0 / 1000;
    assertEquals(threeHundredSecsPer1000m, testLapPace, 0.001);
  }

  /** At these speeds every lap resets in the same tick as the cue, just before the cue reads it. */
  @Test
  public void shouldStateFinishedLapWhenLapResetsInSameTick() {
    assertCuesDescribeFinishedLaps(
        1000.0 / 360, 1000.0 / 180, false, false); // 6:00 /km, sprint at 3:00 /km
  }

  /** At these speeds every lap resets one tick before the cue, so the cue reads the new lap. */
  @Test
  public void shouldStateFinishedLapWhenLapResetsOneTickEarlier() {
    assertCuesDescribeFinishedLaps(
        1000.0 / 330, 1000.0 / 180, false, false); // 5:30 /km, sprint at 3:00 /km
  }

  /**
   * Autolap is off and the lap button is pressed just before each km, so the cue reads the new lap.
   */
  @Test
  public void shouldStateFinishedLapWhenLapButtonPressedJustBeforeCue() {
    assertCuesDescribeFinishedLaps(
        1000.0 / 300, 1000.0 / 180, true, false); // 5:00 /km, sprint at 3:00 /km
  }

  /** The end of lap cue and the distance cue fire in the same tick, so only one is spoken. */
  @Test
  public void shouldSpeakOnceWhenEndOfLapCueIsInSameTick() {
    assertCuesDescribeFinishedLaps(
        1000.0 / 360, 1000.0 / 180, false, true); // 6:00 /km, sprint at 3:00 /km
  }

  /** The end of lap cue fires one tick before the distance cue, which should be suppressed. */
  @Test
  public void shouldSpeakOnceWhenEndOfLapCueIsOneTickEarlier() {
    assertCuesDescribeFinishedLaps(
        1000.0 / 330, 1000.0 / 180, false, true); // 5:30 /km, sprint at 3:00 /km
  }

  /**
   * The lap button is pressed once just after the start, so every autolap ends five ticks after
   * each km. The distance cue fires a few meters before the end of lap cue and should be
   * suppressed.
   *
   * <p>These speeds move an exact binary fraction of a meter per tick (1.5625 m and 2.5 m), so the
   * distances have no rounding errors and every km happens the same way.
   */
  @Test
  public void shouldSpeakOnceWhenEndOfLapCueIsJustAfterKm() {
    double runMetersPerSecond = 3.125; // 5:20 /km
    double sprintMetersPerSecond = 5; // 3:20 /km
    Workout workout = createWorkout(true, true);
    List<Double> lapPaces = recordLapPaces(workout);
    Tracker mockTracker = startWorkout(workout);

    double meters = 0;
    for (int tick = 1; meters < TOTAL_RUN_METERS; tick++) {
      if (tick == 6) {
        // Move every autolap five ticks past the km to test larger distances between distance cue
        // and lap cue. Short lap also gets its own cue.
        workout.onNewLapOrNextStep();
      }
      meters += metersPerTick(meters, runMetersPerSecond, sprintMetersPerSecond);
      tick(workout, mockTracker, tick * TICK_MS, meters);
    }

    assertEquals("number of cues", 4, lapPaces.size());
    // Skipping i = 0 manual lap button press; we are using the lap button press to test
    // larger distance gaps between distance and lap cues.
    for (int i = 1; i < lapPaces.size(); i++) {
      assertEquals(
          "lap pace in cue " + (i + 1),
          finishedLapPace(runMetersPerSecond, sprintMetersPerSecond),
          lapPaces.get(i),
          0.005);
    }
  }

  /**
   * Test with GPS fixes from a real run. The distance cue comes 1.024s after the autolap, causing a
   * duplicate audio cue because it is just outside the previous 1s limit.
   */
  @Test
  public void shouldSpeakOnceIfDistanceCueNearAutolapCue() {
    Workout workout = createWorkout(true, true);
    List<Double> lapPaces = recordLapPaces(workout);
    Tracker mockTracker = startWorkout(workout);

    tick(workout, mockTracker, 410410, 996.88);
    tick(workout, mockTracker, 411405, 999.12);
    tick(workout, mockTracker, 412429, 1001.35);

    assertEquals("number of cues", 1, lapPaces.size());
  }

  /**
   * Simulates a {@code TOTAL_RUN_METERS} run and checks the cue at each km. Every lap is run at
   * {@code runMetersPerSecond}, then sprinted at {@code sprintMetersPerSecond} for the last {@code
   * SPRINT_METERS}, so the finished lap's pace differs from the pace at the start of the next lap.
   *
   * <p>Laps end by autolap, or if {@code useLapButton} is true, by pressing the lap button between
   * the last tick before each km and the tick that reaches it. If {@code endOfLapCue} is true, the
   * end of lap cue is also on, and each km should still be spoken only once.
   */
  private static void assertCuesDescribeFinishedLaps(
      double runMetersPerSecond,
      double sprintMetersPerSecond,
      boolean useLapButton,
      boolean endOfLapCue) {
    Workout workout = createWorkout(!useLapButton, endOfLapCue);
    List<Double> lapPaces = recordLapPaces(workout);
    Tracker mockTracker = startWorkout(workout);

    double meters = 0;
    double nextLapButtonPress = LAP_METERS;
    for (int tick = 1; meters < TOTAL_RUN_METERS; tick++) {
      meters += metersPerTick(meters, runMetersPerSecond, sprintMetersPerSecond);

      // If this tick reaches the next km, press the lap button just before it
      if (useLapButton && meters >= nextLapButtonPress) {
        workout.onNewLapOrNextStep(); // what RunActivity's lap button calls
        nextLapButtonPress += LAP_METERS;
      }

      tick(workout, mockTracker, tick * TICK_MS, meters);
    }

    // One cue per km, each with the pace of the lap that just finished
    assertEquals("number of cues", 3, lapPaces.size());
    for (int i = 0; i < lapPaces.size(); i++) {
      assertEquals(
          "lap pace in cue " + (i + 1),
          finishedLapPace(runMetersPerSecond, sprintMetersPerSecond),
          lapPaces.get(i),
          0.005);
    }
  }

  /** Builds the workout the same way as StartFragment.prepareWorkout(), with the phone's cues. */
  private static Workout createWorkout(boolean autolap, boolean endOfLapCue) {
    // Settings: fall back to the app's own defaults, then turn on what the phone uses
    Resources res = mock(Resources.class);
    SharedPreferences prefs = mock(SharedPreferences.class);
    when(res.getString(anyInt())).thenAnswer(inv -> "key_" + inv.getArgument(0));
    when(prefs.getString(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
    when(prefs.getBoolean(anyString(), anyBoolean())).thenAnswer(inv -> inv.getArgument(1));
    when(prefs.getInt(anyString(), anyInt())).thenAnswer(inv -> inv.getArgument(1));
    if (autolap) {
      turnOn(prefs, R.string.pref_autolap_active); // every 1000 m by default
    }
    if (endOfLapCue) {
      turnOn(prefs, R.string.cue_end_of_lap);
    }
    turnOn(prefs, R.string.cue_distance); // every 1000 m by default
    turnOn(prefs, R.string.cueinfo_total_distance);
    turnOn(prefs, R.string.cueinfo_lap_pace);

    final Workout workout = WorkoutBuilder.createDefaultWorkout(res, prefs, null);
    WorkoutBuilder.prepareWorkout(res, prefs, workout);
    WorkoutBuilder.addAudioCuesToWorkout(res, workout, prefs, prefs);
    return workout;
  }

  /**
   * Records the lap pace of every spoken cue. The distance cue and the end of lap cue share one
   * list of feedback, so this hears both.
   */
  private static List<Double> recordLapPaces(Workout workout) {
    final List<Double> lapPaces = new ArrayList<>();
    Feedback recorder =
        new Feedback() {
          @Override
          public boolean equals(Feedback other) {
            return this == other;
          }

          @Override
          public void emit(Workout w, Context ctx) {
            double lapDistance = w.get(Scope.LAP, Dimension.DISTANCE);
            double lapPace = w.get(Scope.LAP, Dimension.PACE);
            lapPaces.add(lapPace);
            System.out.println(
                "cue at "
                    + w.get(Scope.ACTIVITY, Dimension.DISTANCE)
                    + " m:"
                    + " lap distance "
                    + lapDistance
                    + " m,"
                    + " lap time "
                    + w.get(Scope.LAP, Dimension.TIME)
                    + " s,"
                    + " lap pace "
                    + lapPace
                    + " s/m");
          }
        };
    findDistanceTrigger(workout).triggerAction.add(recorder);
    return lapPaces;
  }

  /** Starts the workout the same way as Tracker.start(). */
  private static Tracker startWorkout(Workout workout) {
    Tracker mockTracker = mock(Tracker.class);
    workout.setTracker(mockTracker);
    // Without text to speech, Workout never clears its filter for repeated cues
    HashMap<String, Object> bindValues = new HashMap<>();
    bindValues.put(Workout.KEY_TTS, mock(RUTextToSpeech.class));
    workout.onBind(workout, bindValues);
    workout.onInit(workout);
    workout.onStart(Scope.ACTIVITY, workout);
    return mockTracker;
  }

  /** Feeds in one data point, then lets the app react to it. */
  private static void tick(Workout workout, Tracker mockTracker, long timeMs, double meters) {
    when(mockTracker.getTimeMs()).thenReturn(timeMs);
    when(mockTracker.getDistance()).thenReturn(meters);
    workout.onTick();
  }

  private static double metersPerTick(
      double meters, double runMetersPerSecond, double sprintMetersPerSecond) {
    boolean sprinting = meters % LAP_METERS >= LAP_METERS - SPRINT_METERS;
    return (sprinting ? sprintMetersPerSecond : runMetersPerSecond) * TICK_S;
  }

  private static double finishedLapPace(double runMetersPerSecond, double sprintMetersPerSecond) {
    return ((LAP_METERS - SPRINT_METERS) / runMetersPerSecond
            + SPRINT_METERS / sprintMetersPerSecond)
        / LAP_METERS;
  }

  private static void turnOn(SharedPreferences prefs, int settingId) {
    when(prefs.getBoolean(eq("key_" + settingId), anyBoolean())).thenReturn(true);
  }

  private static IntervalTrigger findDistanceTrigger(Workout workout) {
    for (Step step : workout.steps) {
      for (Trigger trigger : step.triggers) {
        if (trigger instanceof IntervalTrigger it && it.dimension == Dimension.DISTANCE) {
          return it;
        }
      }
    }
    throw new AssertionError("This workout has no distance cue");
  }
}
