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

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.util.Pair;
import android.view.Window;
import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Vector;
import org.runnerup.R;
import org.runnerup.common.util.Constants;
import org.runnerup.util.HRZoneCalculator;
import org.runnerup.util.HRZones;
import org.runnerup.util.SafeParse;

public class HRZonesActivity extends AppCompatActivity implements Constants {

  private HRZones hrZones;
  private HRZoneCalculator hrZoneCalculator;
  private HRZonesViewModel viewModel;
  private boolean skipSave = false;

  private final HRZonesScreenActions screenActions =
      new HRZonesScreenActions() {
        @Override
        public void onNavigateUp() {
          // Same as the up button of an action bar
          onSupportNavigateUp();
        }

        @Override
        public void onClear() {
          clearHRSettings();
        }

        @Override
        public void onAgeChanged(int age) {
          viewModel.setAge(age);
          putString(R.string.pref_hrz_age, age);
          recomputeMaxHR();
        }

        @Override
        public void onSexSelected(int sex) {
          viewModel.setSex(sex);
          getDefaultPreferences().edit().putInt(getString(R.string.pref_hrz_sex), sex).apply();
          recomputeMaxHR();
        }

        @Override
        public void onMaxHrChanged(int maxHr) {
          setMaxHR(maxHr);
        }

        @Override
        public void onLowChanged(int index, @NonNull String text) {
          viewModel.setLow(index, text);
        }

        @Override
        public void onLowFinished(int index) {
          viewModel.finishLow(index);
        }
      };

  @Override
  public void onCreate(Bundle savedInstanceState) {
    EdgeToEdge.enable(this);
    Window window = getWindow();
    WindowCompat.getInsetsController(window, window.getDecorView())
        .setAppearanceLightStatusBars(false);
    super.onCreate(savedInstanceState);

    hrZones = new HRZones(this);
    hrZoneCalculator = new HRZoneCalculator(this);
    viewModel = new ViewModelProvider(this).get(HRZonesViewModel.class);

    List<String> zoneNames = new ArrayList<>();
    for (int zone = 1; zone <= hrZoneCalculator.getZoneCount(); zone++) {
      Pair<Integer, Integer> lim = hrZoneCalculator.getZoneLimits(zone);
      zoneNames.add(
          String.format(
              Locale.getDefault(),
              "%s %d %d%% - %d%%",
              getString(org.runnerup.common.R.string.Zone),
              zone,
              lim.first,
              lim.second));
    }
    viewModel.setup(
        getInteger(R.string.pref_hrz_age),
        Arrays.asList(getResources().getStringArray(org.runnerup.common.R.array.sexes)),
        getDefaultPreferences().getInt(getString(R.string.pref_hrz_sex), 0),
        getInteger(R.string.pref_hrz_mhr),
        zoneNames);

    setContentView(
        new HRZonesComposeHost(this, viewModel.getUiState(), screenActions).getComposeView());
  }

  private SharedPreferences getDefaultPreferences() {
    return PreferenceManager.getDefaultSharedPreferences(this);
  }

  /** Reads a number that is stored as a text, null if it is not set. */
  private Integer getInteger(@StringRes int key) {
    int value = SafeParse.parseInt(getDefaultPreferences().getString(getString(key), ""), -1);
    return value < 0 ? null : value;
  }

  private void putString(@StringRes int key, int value) {
    getDefaultPreferences().edit().putString(getString(key), Integer.toString(value)).apply();
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (hrZones.isConfigured()) {
      load();
    } else {
      recomputeZones();
    }
  }

  private void load() {
    List<Integer> limits = new ArrayList<>();
    for (int zone = 0; zone <= hrZones.getCount(); zone++) {
      limits.add(hrZones.getHRValues(zone).second);
    }
    viewModel.setLimits(limits);
  }

  private void recomputeMaxHR() {
    HRZonesUiState state = viewModel.getUiState().getValue();
    int age = state.getAge() == null ? 21 : state.getAge();
    // The first entry of the list is male
    setMaxHR(HRZoneCalculator.computeMaxHR(age, state.getSex() == 0));
  }

  private void setMaxHR(int maxHR) {
    viewModel.setMaxHr(maxHR);
    putString(R.string.pref_hrz_mhr, maxHR);
    recomputeZones();
  }

  private void recomputeZones() {
    Integer maxHR = viewModel.getUiState().getValue().getMaxHr();
    int max = maxHR == null ? HRZonesViewModel.DEFAULT_MAX_HR : maxHR;
    int zoneCount = hrZoneCalculator.getZoneCount();
    List<Integer> limits = new ArrayList<>();
    for (int zone = 1; zone <= zoneCount; zone++) {
      limits.add(hrZoneCalculator.computeHRZone(zone, max).first);
    }
    limits.add(hrZoneCalculator.computeHRZone(zoneCount, max).second);
    viewModel.setLimits(limits);
  }

  private void saveHR() {
    List<Integer> limits = viewModel.getLimits();
    if (limits != null) {
      Log.d(getClass().getName(), "saving: " + limits);
      hrZones.save(new Vector<>(limits));
    }
  }

  private void clearHRSettings() {
    new AlertDialog.Builder(this)
        .setTitle(org.runnerup.common.R.string.Clear_heart_rate_zone_settings)
        .setMessage(org.runnerup.common.R.string.Are_you_sure)
        .setPositiveButton(
            org.runnerup.common.R.string.OK,
            (dialog, which) -> {
              getDefaultPreferences()
                  .edit()
                  .remove(getString(R.string.pref_hrz_age))
                  .remove(getString(R.string.pref_hrz_sex))
                  .remove(getString(R.string.pref_hrz_mhr))
                  .apply();
              hrZones.clear();
              dialog.dismiss();
              skipSave = true;
              finish();
            })
        .setNegativeButton(
            org.runnerup.common.R.string.Cancel,
            // Do nothing but close the dialog
            (dialog, which) -> dialog.dismiss())
        .show();
  }

  @Override
  protected void onPause() {
    if (!skipSave) {
      saveHR();
    }
    skipSave = false;
    super.onPause();
  }
}
