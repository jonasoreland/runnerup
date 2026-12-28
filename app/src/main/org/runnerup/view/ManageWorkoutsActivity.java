/*
 * Copyright (C) 2013 jonas.oreland@gmail.com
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

import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Window;
import android.widget.EditText;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import org.runnerup.R;
import org.runnerup.content.WorkoutFileProvider;
import org.runnerup.workout.Workout;
import org.runnerup.workout.WorkoutSerializer;

public class ManageWorkoutsActivity extends AppCompatActivity {

  public static final String WORKOUT_NAME = "";
  public static final String WORKOUT_EDIT_MODE = "workout_edit_mode";

  private ManageWorkoutsViewModel viewModel = null;

  private final ManageWorkoutsScreenActions screenActions =
      new ManageWorkoutsScreenActions() {
        @Override
        public void onNavigateUp() {
          // Same as the up button of an action bar
          onSupportNavigateUp();
        }

        @Override
        public void onToggleExpanded() {
          viewModel.toggleExpanded();
        }

        @Override
        public void onSelect(@NonNull String workout) {
          viewModel.select(workout);
        }

        @Override
        public void onCreateWorkout() {
          createWorkout();
        }

        @Override
        public void onShare(@NonNull String workout) {
          shareWorkout(workout);
        }

        @Override
        public void onEdit(@NonNull String workout) {
          editWorkout(workout);
        }

        @Override
        public void onDelete(@NonNull String workout) {
          confirmDeleteWorkout(workout);
        }
      };

  /** Called when the activity is first created. */
  @Override
  public void onCreate(Bundle savedInstanceState) {
    EdgeToEdge.enable(this);
    Window window = getWindow();
    WindowCompat.getInsetsController(window, window.getDecorView())
        .setAppearanceLightStatusBars(false);
    super.onCreate(savedInstanceState);

    viewModel = new ViewModelProvider(this).get(ManageWorkoutsViewModel.class);
    setContentView(
        new ManageWorkoutsComposeHost(this, viewModel.getUiState(), screenActions)
            .getComposeView());
    listLocal();

    Uri data = getIntent().getData();
    if (data != null) {
      getIntent().setData(null);
      String fileName = getFilename(data);
      if (fileName == null) fileName = "noname";

      try {
        importData(fileName, data);
      } catch (Exception e) {
        new AlertDialog.Builder(this)
            .setTitle(org.runnerup.common.R.string.Error)
            .setMessage(getString(org.runnerup.common.R.string.Failed_to_import) + ": " + fileName)
            .setPositiveButton(
                org.runnerup.common.R.string.OK,
                (dialog, which) -> {
                  dialog.dismiss();
                  ManageWorkoutsActivity.this.finish();
                })
            .show();
      }
    }

    // launch home Activity (with FLAG_ACTIVITY_CLEAR_TOP)
  }

  private String getFilename(Uri data) {
    Log.i(getClass().getName(), "scheme: " + data.toString());
    String name = null;
    if (ContentResolver.SCHEME_FILE.contentEquals(data.getScheme())) {
      name = data.getLastPathSegment();
    } else if (ContentResolver.SCHEME_CONTENT.contentEquals(data.getScheme())) {
      String[] projection = {MediaStore.MediaColumns.DISPLAY_NAME};
      Cursor c = getContentResolver().query(data, projection, null, null, null);
      if (c != null && c.moveToFirst()) {
        final int fileNameColumnId = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
        if (fileNameColumnId >= 0) name = c.getString(fileNameColumnId);
      }
      c.close();
    }
    return name;
  }

  private void importData(String fileName, final Uri data) throws Exception {
    final ContentResolver cr = getContentResolver();
    InputStream is = cr.openInputStream(data);
    if (is == null) {
      throw new Exception("Failed to get input stream");
    }
    Workout w = WorkoutSerializer.readJSON(new BufferedReader(new InputStreamReader(is)));
    is.close();
    if (w == null) throw new Exception("Failed to parse content");

    if (fileName.endsWith(".json")) {
      fileName = fileName.substring(0, fileName.length() - ".json".length());
    }

    final String prefix = getString(org.runnerup.common.R.string.RunnerUp_workout) + ": ";
    if (fileName.startsWith(prefix) && fileName.length() > prefix.length()) {
      fileName = fileName.substring(prefix.length());
    }

    final boolean exists = WorkoutSerializer.getFile(this, fileName).exists();
    final boolean[] selected = {false};

    final String workoutName = fileName;
    AlertDialog.Builder builder =
        new AlertDialog.Builder(this)
            .setTitle(getString(org.runnerup.common.R.string.Import_workout) + ": " + workoutName)
            .setPositiveButton(
                org.runnerup.common.R.string.Yes,
                (dialog, which) -> {
                  dialog.dismiss();
                  String saveName = workoutName;
                  try {
                    if (exists && !selected[0]) {
                      for (int i = 1; i < 25; i++) {
                        saveName = workoutName + "-" + i;
                        if (!WorkoutSerializer.getFile(ManageWorkoutsActivity.this, saveName)
                            .exists()) break;
                      }
                      Toast.makeText(
                              ManageWorkoutsActivity.this,
                              getString(org.runnerup.common.R.string.Saving_as) + " " + saveName,
                              Toast.LENGTH_SHORT)
                          .show();
                    }
                    saveImport(saveName, cr.openInputStream(data));
                  } catch (IOException e) {
                    e.printStackTrace();
                  }
                  launchMain(saveName);
                })
            .setNegativeButton(
                org.runnerup.common.R.string.No,
                (dialog, which) -> {
                  // Do nothing but close the dialog
                  dialog.dismiss();
                  finish();
                });

    if (exists) {
      String[] items = {getString(org.runnerup.common.R.string.Overwrite_existing)};
      builder.setMultiChoiceItems(items, selected, (arg0, arg1, arg2) -> selected[arg1] = arg2);
    }

    builder.show();
  }

  private void saveImport(String file, InputStream is) throws IOException {
    File f = WorkoutSerializer.getFile(this, file);
    BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(f));
    BufferedInputStream in = new BufferedInputStream(is);
    byte[] buf = new byte[1024];
    int bytesRead;
    while ((bytesRead = in.read(buf)) > 0) {
      out.write(buf, 0, bytesRead);
    }
    in.close();
    out.close();
  }

  private void launchMain(String fileName) {
    SharedPreferences pref = PreferenceManager.getDefaultSharedPreferences(this);
    pref.edit()
        .putString(getResources().getString(R.string.pref_advanced_workout), fileName)
        .apply();

    Intent intent =
        new Intent(this, MainLayout.class)
            .putExtra("mode", StartFragment.TAB_ADVANCED)
            .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
    startActivity(intent);
    finish();
  }

  @Override
  protected void onResume() {
    super.onResume();

    listLocal();
  }

  private void listLocal() {
    List<String> names = new ArrayList<>();
    String[] list = WorkoutListAdapter.load(this);
    if (list != null) {
      for (String s : list) {
        names.add(s.substring(0, s.lastIndexOf('.')));
      }
    }
    viewModel.setWorkouts(names);
  }

  private void createWorkout() {
    final Intent intent = new Intent(ManageWorkoutsActivity.this, CreateAdvancedWorkout.class);
    // Set an EditText view to get user input
    final EditText input = new EditText(ManageWorkoutsActivity.this);

    new AlertDialog.Builder(ManageWorkoutsActivity.this)
        .setTitle(org.runnerup.common.R.string.Create_new_workout)
        .setMessage(org.runnerup.common.R.string.Set_workout_name)
        .setView(input)
        .setPositiveButton(
            org.runnerup.common.R.string.OK,
            (dialog, whichButton) -> {
              String value = input.getText().toString().trim();
              if (value.isEmpty()
                  || value.contains("/")
                  || value.contains("\\")
                  || value.contains("..")) {
                Toast.makeText(
                        ManageWorkoutsActivity.this,
                        org.runnerup.common.R.string.Invalid_workout_name,
                        Toast.LENGTH_SHORT)
                    .show();
                return;
              }
              File f = WorkoutSerializer.getFile(getApplicationContext(), value);
              if (f.exists()) {
                Toast.makeText(
                        ManageWorkoutsActivity.this,
                        org.runnerup.common.R.string.Workout_name_already_in_use,
                        Toast.LENGTH_SHORT)
                    .show();
                return;
              }
              intent.putExtra(WORKOUT_NAME, value);
              intent.putExtra(WORKOUT_EDIT_MODE, false);
              startActivity(intent);
            })
        .setNegativeButton(
            org.runnerup.common.R.string.Cancel, (dialog, whichButton) -> dialog.dismiss())
        .show();
  }

  private void confirmDeleteWorkout(String workoutName) {
    new AlertDialog.Builder(ManageWorkoutsActivity.this)
        .setTitle(getString(org.runnerup.common.R.string.Delete_workout) + " " + workoutName)
        .setMessage(org.runnerup.common.R.string.Are_you_sure)
        .setPositiveButton(
            org.runnerup.common.R.string.Yes,
            (dialog, which) -> {
              dialog.dismiss();
              deleteWorkout(workoutName);
            })
        .setNegativeButton(
            org.runnerup.common.R.string.No,
            // Do nothing but close the dialog
            (dialog, which) -> dialog.dismiss())
        .show();
  }

  private void deleteWorkout(String workoutName) {
    File f = WorkoutSerializer.getFile(this, workoutName);
    //noinspection ResultOfMethodCallIgnored
    f.delete();
    SharedPreferences pref = PreferenceManager.getDefaultSharedPreferences(this);
    if (workoutName.contentEquals(
        pref.getString(getResources().getString(R.string.pref_advanced_workout), ""))) {
      pref.edit().putString(getResources().getString(R.string.pref_advanced_workout), "").apply();
    }
    listLocal();
  }

  private void shareWorkout(String name) {
    final Intent intent = new Intent(Intent.ACTION_SEND);
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

    intent.putExtra(
        Intent.EXTRA_SUBJECT,
        getString(org.runnerup.common.R.string.RunnerUp_workout) + ": " + name);
    intent.putExtra(
        Intent.EXTRA_TEXT,
        getString(org.runnerup.common.R.string.HinHere_is_a_workout_I_think_you_might_like));

    intent.setType(WorkoutFileProvider.MIME);
    Uri uri = Uri.parse("content://" + WorkoutFileProvider.AUTHORITY + "/" + name + ".json");
    intent.putExtra(Intent.EXTRA_STREAM, uri);
    startActivity(
        Intent.createChooser(intent, getString(org.runnerup.common.R.string.Share_workout)));
  }

  private void editWorkout(String workoutName) {
    final Intent intent = new Intent(ManageWorkoutsActivity.this, CreateAdvancedWorkout.class);

    intent.putExtra(WORKOUT_NAME, workoutName);
    intent.putExtra(WORKOUT_EDIT_MODE, true);
    startActivity(intent);
  }
}
