package org.runnerup.view;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.Window;
import android.widget.EditText;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;
import java.io.File;
import java.io.IOException;
import org.json.JSONException;
import org.runnerup.R;
import org.runnerup.workout.RepeatStep;
import org.runnerup.workout.Step;
import org.runnerup.workout.Workout;
import org.runnerup.workout.WorkoutSerializer;

public class CreateAdvancedWorkout extends AppCompatActivity {

  private EditWorkoutViewModel viewModel = null;
  private boolean dontAskAgain = false;

  private final EditWorkoutScreenActions screenActions =
      new EditWorkoutScreenActions() {
        @Override
        public void onAddStep() {
          viewModel.addStep(new Step());
        }

        @Override
        public void onAddRepeat() {
          viewModel.addStep(new RepeatStep());
        }

        @Override
        public void onAddStepAfter(@NonNull Step step) {
          viewModel.addStepAfter(step);
        }

        @Override
        public void onDeleteStep(@NonNull Step step) {
          confirmDeleteStep(step);
        }

        @Override
        public void onStepChanged() {
          viewModel.refresh();
          onWorkoutChanged();
        }

        @Override
        public void onSave() {
          saveWorkout();
        }

        @Override
        public void onDiscard() {
          discardWorkout();
        }

        @Override
        public void onRename() {
          renameWorkout();
        }
      };

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    EdgeToEdge.enable(this);
    Window window = getWindow();
    WindowCompat.getInsetsController(window, window.getDecorView())
        .setAppearanceLightStatusBars(false);
    super.onCreate(savedInstanceState);

    Intent intent = getIntent();
    String advWorkoutName = intent.getStringExtra(ManageWorkoutsActivity.WORKOUT_NAME);
    boolean workoutEditMode =
        intent.getBooleanExtra(ManageWorkoutsActivity.WORKOUT_EDIT_MODE, false);

    viewModel = new ViewModelProvider(this).get(EditWorkoutViewModel.class);
    // Keep the edits if the activity is created again, for example when the phone is rotated
    if (viewModel.getWorkout() == null) {
      viewModel.setName(advWorkoutName, workoutEditMode);
      try {
        createAdvancedWorkout(advWorkoutName, workoutEditMode);
      } catch (Exception e) {
        handleWorkoutFileException(e);
      }
    }

    setContentView(
        new EditWorkoutComposeHost(this, viewModel.getUiState(), screenActions).getComposeView());

    // Persist the currently displayed workout name when leaving via the back button so that
    // StartFragment's advanced tab points at (and shows) this workout when we return.
    getOnBackPressedDispatcher()
        .addCallback(
            this,
            new OnBackPressedCallback(true) {
              @Override
              public void handleOnBackPressed() {
                persistCurrentWorkoutName();
                finish();
              }
            });
  }

  private String getWorkoutName() {
    return viewModel.getUiState().getValue().getName();
  }

  private void persistCurrentWorkoutName() {
    SharedPreferences prefs =
        PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
    prefs.edit().putString(getString(R.string.pref_advanced_workout), getWorkoutName()).apply();
  }

  private void createAdvancedWorkout(String name, boolean workoutEditMode)
      throws JSONException, IOException {
    Workout workout;
    if (workoutEditMode) {
      workout = WorkoutSerializer.readFile(getApplicationContext(), name);
    } else {
      workout = new Workout();
      WorkoutSerializer.writeFile(getApplicationContext(), name, workout);
    }
    viewModel.setWorkout(workout);
  }

  private void confirmDeleteStep(Step step) {
    if (dontAskAgain) {
      viewModel.deleteStep(step);
      return;
    }
    new AlertDialog.Builder(this)
        .setMultiChoiceItems(
            new String[] {"Don't ask again"},
            new boolean[] {dontAskAgain},
            (dialog, indexSelected, isChecked) -> dontAskAgain = isChecked)
        .setTitle(org.runnerup.common.R.string.Are_you_sure)
        .setPositiveButton(
            org.runnerup.common.R.string.Yes,
            (dialog, which) -> {
              dialog.dismiss();
              viewModel.deleteStep(step);
            })
        .setNegativeButton(org.runnerup.common.R.string.No, (dialog, which) -> dialog.dismiss())
        .show();
  }

  private void onWorkoutChanged() {
    Workout workout = viewModel.getWorkout();
    if (workout == null) {
      return;
    }
    try {
      WorkoutSerializer.writeFile(getApplicationContext(), getWorkoutName(), workout);
    } catch (Exception ex) {
      new AlertDialog.Builder(this)
          .setTitle(org.runnerup.common.R.string.Failed_to_load_workout)
          .setMessage("" + ex)
          .setPositiveButton(org.runnerup.common.R.string.OK, (dialog, which) -> dialog.dismiss())
          .show();
    }
  }

  private void saveWorkout() {
    try {
      String advWorkoutName = getWorkoutName();
      WorkoutSerializer.writeFile(getApplicationContext(), advWorkoutName, viewModel.getWorkout());
      finish();
    } catch (Exception e) {
      handleWorkoutFileException(e);
    }
  }

  private void handleWorkoutFileException(Exception e) {
    new AlertDialog.Builder(CreateAdvancedWorkout.this)
        .setTitle(getString(org.runnerup.common.R.string.Failed_to_create_workout))
        .setMessage(e.toString())
        .setPositiveButton(org.runnerup.common.R.string.OK, (dialog, which) -> dialog.dismiss())
        .show();
  }

  private void discardWorkout() {
    new AlertDialog.Builder(CreateAdvancedWorkout.this)
        .setTitle(org.runnerup.common.R.string.Delete_workout)
        .setMessage(org.runnerup.common.R.string.Are_you_sure)
        .setPositiveButton(
            org.runnerup.common.R.string.Yes,
            (dialog, which) -> {
              dialog.dismiss();
              String name = getWorkoutName();
              File f = WorkoutSerializer.getFile(getApplicationContext(), name);
              //noinspection ResultOfMethodCallIgnored
              f.delete();
              finish();
            })
        .setNegativeButton(org.runnerup.common.R.string.No, (dialog, which) -> dialog.dismiss())
        .show();
  }

  private void renameWorkout() {
    final EditText newWorkoutNameEditText = new EditText(CreateAdvancedWorkout.this);
    newWorkoutNameEditText.setHint(org.runnerup.common.R.string.Enter_new_workout_name);
    newWorkoutNameEditText.setInputType(InputType.TYPE_CLASS_TEXT);
    newWorkoutNameEditText.setSingleLine(true);
    newWorkoutNameEditText.setMaxLines(1);
    newWorkoutNameEditText.setText(getWorkoutName());

    new AlertDialog.Builder(CreateAdvancedWorkout.this)
        .setView(newWorkoutNameEditText)
        .setPositiveButton(
            org.runnerup.common.R.string.OK,
            (dialog, which) -> {
              String newWorkoutName = newWorkoutNameEditText.getText().toString().trim();
              String oldWorkoutName = getWorkoutName().trim();
              if (newWorkoutName.isEmpty()
                  || newWorkoutName.contains("/")
                  || newWorkoutName.contains("\\")
                  || newWorkoutName.contains("..")) {
                Toast.makeText(
                        CreateAdvancedWorkout.this,
                        org.runnerup.common.R.string.Invalid_workout_name,
                        Toast.LENGTH_SHORT)
                    .show();
                return;
              }
              if (newWorkoutName.equals(oldWorkoutName)) {
                Toast.makeText(
                        CreateAdvancedWorkout.this,
                        org.runnerup.common.R.string.New_workout_name_is_the_same_as_the_old_one,
                        Toast.LENGTH_SHORT)
                    .show();
                return;
              }
              File f = WorkoutSerializer.getFile(getApplicationContext(), newWorkoutName);
              if (f.exists()) {
                Toast.makeText(
                        CreateAdvancedWorkout.this,
                        org.runnerup.common.R.string.Workout_name_already_in_use,
                        Toast.LENGTH_SHORT)
                    .show();
                return;
              }
              try {
                WorkoutSerializer.writeFile(
                    getApplicationContext(), newWorkoutName, viewModel.getWorkout());
                File oldFile = WorkoutSerializer.getFile(getApplicationContext(), oldWorkoutName);
                if (!oldFile.delete()) throw new IOException("Failed to delete old workout file");
                SharedPreferences prefs =
                    PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
                String key = getString(R.string.pref_advanced_workout);
                if (oldWorkoutName.contentEquals(prefs.getString(key, ""))) {
                  prefs.edit().putString(key, newWorkoutName).apply();
                }
                viewModel.setName(newWorkoutName, true);
                dialog.dismiss();
                finish();
              } catch (Exception e) {
                handleWorkoutFileException(e);
              }
            })
        .setNegativeButton(org.runnerup.common.R.string.Cancel, (dialog, which) -> dialog.dismiss())
        .show();
  }
}
