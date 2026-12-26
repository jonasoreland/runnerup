/*
 * Copyright (C) 2012 - 2013 jonas.oreland@gmail.com
 *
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

package org.runnerup.view;

import android.annotation.SuppressLint;
import android.app.KeyguardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.preference.PreferenceManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Timer;
import java.util.TimerTask;
import org.runnerup.BuildConfig;
import org.runnerup.R;
import org.runnerup.common.tracker.TrackerState;
import org.runnerup.common.util.Constants;
import org.runnerup.tracker.Tracker;
import org.runnerup.tracker.component.TrackerHRM;
import org.runnerup.util.Formatter;
import org.runnerup.util.TickListener;
import org.runnerup.util.ViewUtil;
import org.runnerup.workout.Intensity;
import org.runnerup.workout.Scope;
import org.runnerup.workout.Step;
import org.runnerup.workout.Workout;

public class RunActivity extends AppCompatActivity implements TickListener {
  private Workout workout = null;
  private Tracker mTracker = null;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final ActivityResultLauncher<Intent> detailActivityLauncher =
      registerForActivityResult(
          new ActivityResultContracts.StartActivityForResult(),
          result -> handleActivityResult(0, result.getResultCode(), result.getData()));
  private final ActivityResultLauncher<Intent> pausedDetailActivityLauncher =
      registerForActivityResult(
          new ActivityResultContracts.StartActivityForResult(),
          result -> handleActivityResult(1, result.getResultCode(), result.getData()));

  private RunComposeHost composeHost = null;
  private RunUiState currentUiState = null;
  private TextView countdownProxyView = null;
  private TextView hrDebugProxyView = null;
  private Step currentStep = null;
  private Formatter formatter = null;
  private String velocityLabel = "";
  private String lapButtonText = "";
  private boolean lockButtons = false;
  // A circular buffer for tap events
  private final long[] mTapArray = {0, 0};
  private int mTapIndex = 0;
  private boolean buttonsLocked = false;

  static class WorkoutRow {
    Step step = null;
    public int level;
  }

  private final ArrayList<WorkoutRow> workoutRows = new ArrayList<>();

  @SuppressLint("SourceLockedOrientationActivity")
  @Override
  public void onCreate(Bundle savedInstanceState) {
    EdgeToEdge.enable(this);
    Window window = getWindow();
    WindowCompat.getInsetsController(window, window.getDecorView())
        .setAppearanceLightStatusBars(false);
    super.onCreate(savedInstanceState);
    if (!isLargeScreen()) {
      setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }

    formatter = new Formatter(this);
    velocityLabel = formatter.formatVelocityLabel();

    countdownProxyView = new TextView(this);
    countdownProxyView.setVisibility(View.INVISIBLE);

    final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
    final Resources res = this.getResources();
    final KeyguardManager km = ContextCompat.getSystemService(this, KeyguardManager.class);
    lockButtons = prefs.getBoolean(res.getString(R.string.pref_lock_run), false);
    final boolean showOnLockScreen =
        prefs.getBoolean(res.getString(R.string.pref_show_on_lock_screen), true);
    final boolean keepScreenOn =
        prefs.getBoolean(res.getString(R.string.pref_keep_screen_on), false);
    buttonsLocked = lockButtons && showOnLockScreen;

    if (prefs.getBoolean(res.getString(R.string.pref_bt_debug), false)) {
      hrDebugProxyView = new TextView(this);
    } else {
      hrDebugProxyView = null;
    }

    currentUiState =
        new RunUiState(
            velocityLabel,
            false,
            false,
            new MetricRowState("", "", "", ""),
            new MetricRowState("", "", "", ""),
            new MetricRowState("", "", "", ""),
            new MetricRowState("", "", "", ""),
            "",
            false,
            Collections.emptyList(),
            0,
            false,
            "",
            lapButtonText,
            false,
            buttonsLocked);

    composeHost =
        new RunComposeHost(
            this,
            currentUiState,
            this::onNewLapClick,
            this::onPauseButtonClick,
            this::onStopButtonClick,
            this::onScreenTap);
    setContentView(composeHost.getComposeView());

    bindGpsTracker();

    getOnBackPressedDispatcher()
        .addCallback(
            this,
            new OnBackPressedCallback(true) {
              @Override
              public void handleOnBackPressed() {
                // Ignore back while in an activity and the device is unlocked
                assert km != null;
                if (km.isKeyguardLocked()) {
                  // Original state is re-enabled on resume
                  showOnLockScreen(false);
                }
              }
            });
    ViewUtil.Insets(composeHost.getComposeView(), true);

    showOnLockScreen(showOnLockScreen);
    if (keepScreenOn) {
      window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    } else {
      window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
  }

  private void onScreenTap(long time) {
    if (!lockButtons) {
      return;
    }
    // Check circular buffer for mTapArray.length+1 tap events within time
    final int maxTapTime = 1000;
    if (mTapArray[mTapIndex] != 0 && time - mTapArray[mTapIndex] < maxTapTime) {
      buttonsLocked = !buttonsLocked;
      Arrays.fill(mTapArray, 0);
      // set index so next tap is not message
      mTapIndex = 1;
      if (currentUiState != null && composeHost != null) {
        currentUiState =
            new RunUiState(
                currentUiState.getVelocityLabel(),
                currentUiState.getShowHr(),
                currentUiState.getShowInterval(),
                currentUiState.getTotal(),
                currentUiState.getInterval(),
                currentUiState.getLap(),
                currentUiState.getCurrent(),
                currentUiState.getCountdownText(),
                currentUiState.getCountdownVisible(),
                currentUiState.getWorkoutRows(),
                currentUiState.getCurrentStepIndex(),
                currentUiState.getHrDebugVisible(),
                currentUiState.getHrDebugText(),
                currentUiState.getLapButtonText(),
                currentUiState.isPaused(),
                buttonsLocked);
        composeHost.updateState(currentUiState);
      }
    } else {
      if (mTapIndex == 0) {
        Toast.makeText(
                getApplicationContext(),
                getResources()
                    .getString(org.runnerup.common.R.string.Lock_activity_buttons_message),
                Toast.LENGTH_SHORT)
            .show();
      }
      mTapArray[mTapIndex] = time;
      mTapIndex = (mTapIndex + 1) % mTapArray.length;
    }
  }

  private boolean isLargeScreen() {
    int screenSize =
        getResources().getConfiguration().screenLayout & Configuration.SCREENLAYOUT_SIZE_MASK;
    return screenSize >= Configuration.SCREENLAYOUT_SIZE_LARGE;
  }

  @Override
  public void onConfigurationChanged(@NonNull Configuration newConfig) {
    super.onConfigurationChanged(newConfig);
    Log.d(getClass().getName(), "onConfigurationChange => do NOTHING!!");
  }

  @Override
  public void onPause() {
    super.onPause();
  }

  @Override
  public void onResume() {
    final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
    final Resources res = this.getResources();
    final boolean showOnLockScreen =
        prefs.getBoolean(res.getString(R.string.pref_show_on_lock_screen), true);

    super.onResume();
    showOnLockScreen(showOnLockScreen);
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    unbindGpsTracker();
    stopTimer();
  }

  private void onGpsTrackerBound() {
    if (mTracker == null) {
      // should not happen
      return;
    }

    workout = mTracker.getWorkout();
    if (workout == null) {
      // should not happen
      return;
    }

    {
      /*
       * Countdown view can't be bound until RunActivity is started
       *   since it's not created until then
       */
      HashMap<String, Object> bindValues = new HashMap<>();
      bindValues.put(Workout.KEY_COUNTER_VIEW, countdownProxyView);
      workout.onBind(workout, bindValues);
    }

    startTimer();

    populateWorkoutList();
    lapButtonText = getString(org.runnerup.common.R.string.Lap);
    mTracker.displayNotificationState();
  }

  private void populateWorkoutList() {
    workoutRows.clear();
    List<Workout.StepListEntry> list = workout.getStepList();
    for (Workout.StepListEntry aList : list) {
      WorkoutRow row = new WorkoutRow();
      row.level = aList.level();
      row.step = aList.step();
      workoutRows.add(row);
    }
  }

  private Timer timer = null;

  private void startTimer() {
    timer = new Timer();
    timer.schedule(
        new TimerTask() {
          @Override
          public void run() {
            RunActivity.this.handler.post(RunActivity.this::onTick);
          }
        },
        0,
        500);
  }

  private void stopTimer() {
    if (timer != null) {
      timer.cancel();
      timer.purge();
      timer = null;
    }
  }

  private Location l = null;

  public void onTick() {
    if (workout != null) {
      workout.onTick();
      updateView();

      if (mTracker != null) {
        Location l2 = mTracker.getLastKnownLocation();
        if (l2 != null && !l2.equals(l)) {
          l = l2;
        }
      }
    }
  }

  private void handleActivityResult(int requestCode, int resultCode, Intent data) {
    if (workout == null) {
      // "should not happen"
      finish();
      return;
    }
    if (resultCode == AppCompatActivity.RESULT_OK) {
      /*
       * they saved
       */
      Double manualDistance =
          data != null && data.hasExtra("MANUAL_DISTANCE")
              ? data.getDoubleExtra("MANUAL_DISTANCE", 0)
              : null;
      workout.onComplete(Scope.ACTIVITY, workout);
      if (mTracker != null) {
        mTracker.completeActivity(/* save= */ true, manualDistance);
      }
      mTracker = null;
      finish();
    } else if (resultCode == AppCompatActivity.RESULT_CANCELED) {
      /*
       * they discarded
       */
      workout.onComplete(Scope.ACTIVITY, workout);
      if (mTracker != null) {
        mTracker.completeActivity(/* save= */ false, /* manualDistance= */ null);
      }
      mTracker = null;
      finish();
    } else if (resultCode == AppCompatActivity.RESULT_FIRST_USER) {
      startTimer();
      if (requestCode == 0) {
        workout.onResume(workout);
        // else: we were paused before stopButtonClick...don't resume
      }
    } else {
      if (BuildConfig.DEBUG) {
        throw new AssertionError();
      }
    }
  }

  private void newLap() {
    if (workout != null) {
      workout.onNewLapOrNextStep();
    }
  }

  private void togglePause() {
    if (workout == null) {
      // "should not happen"
      return;
    }

    if (workout.isPaused()) {
      workout.onResume(workout);
    } else {
      workout.onPause(workout);
    }
    updateView();
  }

  private void doStop() {
    if (timer != null) {
      workout.onStop(workout);
      stopTimer(); // set timer=null;
      ServiceCompat.stopForeground(mTracker, ServiceCompat.STOP_FOREGROUND_REMOVE);
      Intent intent = new Intent(RunActivity.this, DetailActivity.class);
      /*
       * The same activity is used to show details and to save
       * activity they show almost the same information
       */
      intent.putExtra("mode", "save");
      intent.putExtra("ID", mTracker.getActivityId());
      if (workout.isPaused()) {
        pausedDetailActivityLauncher.launch(intent);
      } else {
        detailActivityLauncher.launch(intent);
      }
    }
  }

  private void onNewLapClick() {
    if (mTracker != null && workout != null) {
      newLap();
    }
  }

  private void onPauseButtonClick() {
    if (buttonsLocked) {
      Toast.makeText(
              getApplicationContext(),
              getResources().getString(org.runnerup.common.R.string.Lock_activity_buttons_message),
              Toast.LENGTH_SHORT)
          .show();
    } else {
      togglePause();
    }
  }

  private void onStopButtonClick() {
    if (buttonsLocked) {
      Toast.makeText(
              getApplicationContext(),
              getResources().getString(org.runnerup.common.R.string.Lock_activity_buttons_message),
              Toast.LENGTH_SHORT)
          .show();
    } else {
      doStop();
    }
  }

  @Override
  public boolean onKeyDown(int keyCode, KeyEvent event) {
    final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
    final Resources res = this.getResources();
    final boolean volumeButtonControls =
        prefs.getBoolean(res.getString(R.string.pref_volume_button_controls), false);

    if (volumeButtonControls
        && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
      return true;
    }
    return super.onKeyDown(keyCode, event);
  }

  @Override
  public boolean onKeyUp(int keyCode, KeyEvent event) {
    final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
    final Resources res = this.getResources();
    final boolean volumeButtonControls =
        prefs.getBoolean(res.getString(R.string.pref_volume_button_controls), false);

    if (volumeButtonControls
        && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
      switch (keyCode) {
        case KeyEvent.KEYCODE_VOLUME_UP:
          newLap();
          break;
        case KeyEvent.KEYCODE_VOLUME_DOWN:
          togglePause();
      }
      return true;
    }
    return super.onKeyUp(keyCode, event);
  }

  private void showOnLockScreen(boolean enabled) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(enabled);
    } else {
      setShowWhenLockedPreOreo(enabled);
    }
  }

  @SuppressWarnings("deprecation")
  private void setShowWhenLockedPreOreo(boolean enabled) {
    Window window = getWindow();
    if (enabled) {
      window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
    } else {
      window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
    }
  }

  private void updateView() {
    if (mTracker == null) {
      return;
    }
    boolean isPaused = workout != null && workout.isPaused();
    if (mTracker.getState() == TrackerState.STOPPED && !isPaused) {
      doStop();
      return;
    }
    if (workout == null) {
      // "should not happen"
      return;
    }

    double ad = workout.getDistance(Scope.ACTIVITY);
    double at = workout.getTime(Scope.ACTIVITY);
    double ap = workout.getSpeed(Scope.ACTIVITY);

    double ld = workout.getDistance(Scope.LAP);
    double lt = workout.getTime(Scope.LAP);
    double lp = workout.getSpeed(Scope.LAP);

    boolean showInterval =
        this.currentStep != null
            && workout.getWorkoutType() != Constants.WORKOUT_TYPE.BASIC
            && this.currentStep.getIntensity() == Intensity.ACTIVE;

    String intTime = "";
    String intDist = "";
    String intPace = "";
    if (showInterval) {
      double id = workout.getDistance(Scope.STEP);
      double it = workout.getTime(Scope.STEP);
      double ip = workout.getSpeed(Scope.STEP);
      intTime = formatter.formatElapsedTime(Formatter.Format.TXT_SHORT, Math.round(it));
      intDist = formatter.formatDistance(Formatter.Format.TXT_LONG, Math.round(id));
      intPace = formatter.formatVelocityByPreferredUnit(Formatter.Format.TXT_SHORT, ip);
    }

    double cp = workout.getSpeed(Scope.CURRENT);

    boolean showHr = mTracker.isComponentConnected(TrackerHRM.NAME);
    String actHr = "";
    String lapHrStr = "";
    String intHrStr = "";
    String curHrStr = "";
    boolean hrDebugVisible = false;
    String hrDebugText = "";
    if (showHr) {
      actHr =
          formatter.formatHeartRate(
              Formatter.Format.TXT_SHORT, workout.getHeartRate(Scope.ACTIVITY));
      lapHrStr =
          formatter.formatHeartRate(Formatter.Format.TXT_SHORT, workout.getHeartRate(Scope.LAP));
      intHrStr =
          formatter.formatHeartRate(Formatter.Format.TXT_SHORT, workout.getHeartRate(Scope.STEP));
      curHrStr =
          formatter.formatHeartRate(
              Formatter.Format.TXT_SHORT, workout.getHeartRate(Scope.CURRENT));
      if (hrDebugProxyView != null) {
        mTracker.setHrDebug(hrDebugProxyView);
        hrDebugVisible = true;
        hrDebugText = hrDebugProxyView.getText().toString();
      }
    }

    Step curr = workout.getCurrentStep();
    if (curr != currentStep) {
      currentStep = curr;
    }

    int currentIdx = getPosition(workoutRows, currentStep);
    List<RunWorkoutRowState> rows = buildWorkoutRowStates();

    CharSequence countdownCs = countdownProxyView.getText();
    String countdownRaw = countdownCs != null ? countdownCs.toString() : "";
    boolean countdownVisible =
        countdownProxyView.getVisibility() == View.VISIBLE && !countdownRaw.isEmpty();
    String countdownText = countdownVisible ? countdownRaw : "";

    currentUiState =
        new RunUiState(
            velocityLabel,
            showHr,
            showInterval,
            new MetricRowState(
                formatter.formatElapsedTime(Formatter.Format.TXT_SHORT, Math.round(at)),
                formatter.formatDistance(Formatter.Format.TXT_SHORT, Math.round(ad)),
                formatter.formatVelocityByPreferredUnit(Formatter.Format.TXT_SHORT, ap),
                actHr),
            new MetricRowState(intTime, intDist, intPace, intHrStr),
            new MetricRowState(
                formatter.formatElapsedTime(Formatter.Format.TXT_SHORT, Math.round(lt)),
                formatter.formatDistance(Formatter.Format.TXT_LONG, Math.round(ld)),
                formatter.formatVelocityByPreferredUnit(Formatter.Format.TXT_SHORT, lp),
                lapHrStr),
            new MetricRowState(
                "",
                "",
                formatter.formatVelocityByPreferredUnit(Formatter.Format.TXT_SHORT, cp),
                curHrStr),
            countdownText,
            countdownVisible,
            rows,
            currentIdx,
            hrDebugVisible,
            hrDebugText,
            lapButtonText,
            workout.isPaused(),
            buttonsLocked);

    if (composeHost != null) {
      composeHost.updateState(currentUiState);
    }
  }

  private List<RunWorkoutRowState> buildWorkoutRowStates() {
    Resources res = getResources();
    ArrayList<RunWorkoutRowState> result = new ArrayList<>(workoutRows.size());
    for (WorkoutRow row : workoutRows) {
      Step step = row.step;
      if (step == null) {
        continue;
      }
      String intensity = res.getString(step.getIntensity().getTextId());
      String durationType = "";
      String durationValue = "";
      if (step.getDurationType() != null) {
        durationType = res.getString(step.getDurationType().getTextId());
        durationValue =
            formatter.format(
                Formatter.Format.TXT_LONG, step.getDurationType(), step.getDurationValue());
      }
      if (step.getIntensity() == Intensity.REPEAT) {
        if (step.getCurrentRepeat() >= step.getRepeatCount()) {
          durationValue = getString(org.runnerup.common.R.string.Finished);
        } else {
          durationValue =
              String.format(
                  Locale.getDefault(),
                  "%d/%d",
                  (step.getCurrentRepeat() + 1),
                  step.getRepeatCount());
        }
      }
      String targetPace;
      if (step.getTargetType() == null) {
        targetPace = "";
      } else {
        double minValue = step.getTargetValue().minValue;
        double maxValue = step.getTargetValue().maxValue;
        if (minValue == maxValue) {
          targetPace = formatter.format(Formatter.Format.TXT_SHORT, step.getTargetType(), minValue);
        } else {
          targetPace =
              String.format(
                  Locale.getDefault(),
                  "%s-%s",
                  formatter.format(Formatter.Format.TXT_SHORT, step.getTargetType(), minValue),
                  formatter.format(Formatter.Format.TXT_SHORT, step.getTargetType(), maxValue));
        }
      }
      result.add(
          new RunWorkoutRowState(
              intensity, row.level, durationType, durationValue, targetPace, currentStep == step));
    }
    return result;
  }

  private int getPosition(ArrayList<WorkoutRow> workoutRows, Step currentActivity) {
    for (int i = 0; i < workoutRows.size(); i++) {
      if (workoutRows.get(i).step == currentActivity) return i;
    }
    return 0;
  }

  private boolean mIsBound = false;

  private final ServiceConnection mConnection =
      new ServiceConnection() {
        public void onServiceConnected(ComponentName className, IBinder service) {
          if (mTracker == null) {
            mTracker = ((Tracker.LocalBinder) service).getService();
            RunActivity.this.onGpsTrackerBound();
          }
        }

        public void onServiceDisconnected(ComponentName className) {
          mIsBound = false;
          mTracker = null;
        }
      };

  private void bindGpsTracker() {
    mIsBound =
        getApplicationContext()
            .bindService(new Intent(this, Tracker.class), mConnection, Context.BIND_AUTO_CREATE);
  }

  private void unbindGpsTracker() {
    if (mIsBound) {
      getApplicationContext().unbindService(mConnection);
      mIsBound = false;
    }
  }
}
