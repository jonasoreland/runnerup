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

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.DatePicker;
import android.widget.LinearLayout;
import android.widget.TimePicker;
import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import java.util.Arrays;
import java.util.Calendar;
import org.runnerup.common.util.Constants.DB;
import org.runnerup.db.DBHelper;
import org.runnerup.util.Formatter;
import org.runnerup.workout.Sport;

public class ManualActivity extends AppCompatActivity {

  private SQLiteDatabase mDB = null;
  private ManualViewModel viewModel = null;

  private final ManualScreenActions screenActions =
      new ManualScreenActions() {
        @Override
        public void onNavigateUp() {
          // Same as the up button of an action bar
          onSupportNavigateUp();
        }

        @Override
        public void onSave() {
          saveEntry();
        }

        @Override
        public void onSportSelected(int sport) {
          viewModel.setSport(sport);
        }

        @Override
        public void onDateClick() {
          showDatePicker();
        }

        @Override
        public void onTimeClick() {
          showTimePicker();
        }

        @Override
        public void onDurationChanged(long seconds) {
          viewModel.setDuration(seconds);
        }

        @Override
        public void onDistanceChanged(long meters) {
          viewModel.setDistance(meters);
        }

        @Override
        public void onNotesChanged(@NonNull String notes) {
          viewModel.setNotes(notes);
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

    mDB = DBHelper.getWritableDatabase(this);

    viewModel = new ViewModelProvider(this).get(ManualViewModel.class);
    viewModel.setSports(Arrays.asList(Sport.getStringArray(getResources())));

    setContentView(
        new ManualComposeHost(this, viewModel.getUiState(), new Formatter(this), screenActions)
            .getComposeView());
  }

  @Override
  public void onDestroy() {
    DBHelper.closeDB(mDB);
    super.onDestroy();
  }

  private void showDatePicker() {
    Calendar start = getStart();
    DatePicker picker = new DatePicker(this);
    picker.updateDate(
        start.get(Calendar.YEAR), start.get(Calendar.MONTH), start.get(Calendar.DAY_OF_MONTH));
    showPicker(
        org.runnerup.common.R.string.Date,
        picker,
        () -> viewModel.setDate(picker.getYear(), picker.getMonth(), picker.getDayOfMonth()));
  }

  private void showTimePicker() {
    Calendar start = getStart();
    TimePicker picker = new TimePicker(this);
    picker.setIs24HourView(true);
    picker.setHour(start.get(Calendar.HOUR_OF_DAY));
    picker.setMinute(start.get(Calendar.MINUTE));
    showPicker(
        org.runnerup.common.R.string.Start_hour,
        picker,
        () -> viewModel.setTime(picker.getHour(), picker.getMinute()));
  }

  private Calendar getStart() {
    Calendar start = Calendar.getInstance();
    start.setTimeInMillis(viewModel.getUiState().getValue().getStartTimeMillis());
    return start;
  }

  private void showPicker(@StringRes int title, View picker, Runnable onOk) {
    LinearLayout layout = new LinearLayout(this);
    layout.setGravity(Gravity.CENTER);
    layout.addView(picker);

    new AlertDialog.Builder(this)
        .setTitle(title)
        .setView(layout)
        .setPositiveButton(org.runnerup.common.R.string.OK, (dialog, which) -> onOk.run())
        .setNegativeButton(org.runnerup.common.R.string.Cancel, null)
        .show();
  }

  private void saveEntry() {
    ManualUiState state = viewModel.getUiState().getValue();
    String notes = state.getNotes().trim();

    ContentValues save = new ContentValues();
    if (!notes.isEmpty()) {
      save.put(DB.ACTIVITY.COMMENT, notes);
    }
    save.put(DB.ACTIVITY.DISTANCE, (double) state.getDistanceMeters());
    save.put(DB.ACTIVITY.TIME, state.getDurationSeconds());
    save.put(DB.ACTIVITY.START_TIME, state.getStartTimeMillis() / 1000);
    save.put(DB.ACTIVITY.SPORT, state.getSport());
    long id = mDB.insert(DB.ACTIVITY.TABLE, null, save);

    ContentValues lap = new ContentValues();
    lap.put(DB.LAP.ACTIVITY, id);
    lap.put(DB.LAP.LAP, 0);
    lap.put(DB.LAP.INTENSITY, DB.INTENSITY.ACTIVE);
    lap.put(DB.LAP.TIME, state.getDurationSeconds());
    lap.put(DB.LAP.DISTANCE, (double) state.getDistanceMeters());
    mDB.insert(DB.LAP.TABLE, null, lap);

    finish();
  }
}
