package org.runnerup.workout;

/*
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class TargetTriggerTest {
  private static final int MOVING_AVERAGE_SECONDS = 20;

  private MockedStatic<Log> log;

  @Before
  public void setUp() {
    log = mockStatic(Log.class);
  }

  @After
  public void tearDown() {
    log.close();
  }

  /** Runs one tick per second with the heart rate above the range; returns cue times. */
  private static List<Integer> cueTimesOutOfRange(int graceSeconds, int seconds) {
    final int[] now = {0};
    List<Integer> cues = new ArrayList<>();

    Workout workout = mock(Workout.class);
    when(workout.isEnabled(any(), any())).thenReturn(true);
    when(workout.get(Scope.STEP, Dimension.TIME)).thenAnswer(i -> (double) now[0]);
    when(workout.get(Scope.CURRENT, Dimension.HR)).thenReturn(170d);
    doAnswer(
            i -> {
              cues.add(now[0]);
              return null;
            })
        .when(workout)
        .addFeedback(any());

    TargetTrigger trigger = new TargetTrigger(Dimension.HR, MOVING_AVERAGE_SECONDS, graceSeconds);
    trigger.range = new Range(130, 150);
    trigger.triggerAction.add(mock(Feedback.class));
    trigger.onStart(Scope.STEP, workout);

    for (now[0] = 0; now[0] <= seconds; now[0]++) {
      trigger.onTick(workout);
    }
    return cues;
  }

  @Test
  public void firstCueHonoursShortGracePeriod() {
    List<Integer> cues = cueTimesOutOfRange(5, 60);

    assertEquals(6, (int) cues.get(0));
    assertEquals(6, cues.get(1) - cues.get(0));
  }

  @Test
  public void firstCueKeepsDefaultDelayForLongGracePeriod() {
    List<Integer> cues = cueTimesOutOfRange(30, 60);

    assertEquals(21, (int) cues.get(0));
    assertEquals(31, cues.get(1) - cues.get(0));
  }
}
