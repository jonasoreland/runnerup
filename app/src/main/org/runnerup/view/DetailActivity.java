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

import static org.runnerup.content.ActivityProvider.GPX_MIME;
import static org.runnerup.content.ActivityProvider.TCX_MIME;

import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import org.runnerup.BuildConfig;
import org.runnerup.common.util.Constants;
import org.runnerup.content.ActivityProvider;
import org.runnerup.db.ActivityCleaner;
import org.runnerup.db.DBHelper;
import org.runnerup.db.PathSimplifier;
import org.runnerup.export.SyncManager;
import org.runnerup.export.Synchronizer;
import org.runnerup.export.Synchronizer.Feature;
import org.runnerup.util.Bitfield;
import org.runnerup.util.FileNameHelper;
import org.runnerup.util.Formatter;
import org.runnerup.util.GraphWrapper;
import org.runnerup.util.MapViewWrapper;
import org.runnerup.util.MapWrapper;
import org.runnerup.workout.Sport;

public class DetailActivity extends AppCompatActivity implements Constants {

  private long mID = 0;
  private SQLiteDatabase mDB = null;
  private final HashSet<String> pendingSynchronizers = new HashSet<>();
  private final HashSet<String> alreadySynched = new HashSet<>();
  private final Map<String, String> synchedExternalId = new HashMap<>();

  private ContentValues[] laps = null;
  private final ArrayList<ContentValues> reports = new ArrayList<>();

  private int mode; // 0 == save 1 == details
  private static final int MODE_SAVE = 0;
  private static final int MODE_DETAILS = 1;
  private boolean uploading = false;

  private DetailViewModel viewModel = null;
  private SyncManager syncManager = null;
  private Formatter formatter = null;

  private final ActivityResultLauncher<Intent> accountListLauncher =
      registerForActivityResult(
          new ActivityResultContracts.StartActivityForResult(), result -> requery());

  private final ActivityResultLauncher<Intent> configureLauncher =
      registerForActivityResult(
          new ActivityResultContracts.StartActivityForResult(),
          result -> {
            syncManager.onActivityResult(
                SyncManager.CONFIGURE_REQUEST, result.getResultCode(), result.getData());
            requery();
          });

  private MapWrapper mapWrapper = null;
  private GraphWrapper graphWrapper;
  private long mStartTime = 0; // activity start time in unix timestamp
  private ContentValues headerData = new ContentValues();
  private static final String STATE_SELECTED_TAB = "selectedTab";
  private static final String STATE_NOTES = "notes";

  /** Called when the activity is first created. */
  @Override
  public void onCreate(Bundle savedInstanceState) {
    EdgeToEdge.enable(this);
    Window window = getWindow();
    WindowCompat.getInsetsController(window, window.getDecorView())
        .setAppearanceLightStatusBars(false);
    super.onCreate(savedInstanceState);
    if (BuildConfig.OSMDROID_ENABLED || BuildConfig.MAPBOX_ENABLED) {
      // MapBox or Osmdroid, set mapWrapper.
      MapWrapper.start(this);
    }
    Intent intent = getIntent();
    mID = intent.getLongExtra("ID", -1);
    String intentMode = intent.getStringExtra("mode");

    mDB = DBHelper.getReadableDatabase(this);
    syncManager = new SyncManager(this);
    syncManager.setAuthLauncher(configureLauncher);
    formatter = new Formatter(this);

    if (intentMode.contentEquals("save")) {
      this.mode = MODE_SAVE;
    } else if (intentMode.contentEquals("details")) {
      this.mode = MODE_DETAILS;
    } else {
      if (BuildConfig.DEBUG) {
        throw new AssertionError();
      }
    }

    View mapView = null;
    if (BuildConfig.OSMDROID_ENABLED || BuildConfig.MAPBOX_ENABLED) {
      mapView = new MapViewWrapper(this);
      mapWrapper = new MapWrapper(this, mDB, mID, formatter, mapView);
      mapWrapper.onCreate(savedInstanceState);
    }

    LinearLayout graphView = new LinearLayout(this);
    graphView.setOrientation(LinearLayout.VERTICAL);
    HRZonesBar hrZonesView = new HRZonesBar(this);

    viewModel = new ViewModelProvider(this).get(DetailViewModel.class);
    viewModel.setup(
        /* saveMode= */ mode == MODE_SAVE,
        /* hasMap= */ mapView != null,
        Arrays.asList(Sport.getStringArray(getResources())));
    viewModel.setEdit(mode == MODE_SAVE);
    fillHeaderData();
    requery();
    if (savedInstanceState != null) {
      viewModel.selectTab(
          DetailTab.valueOf(
              savedInstanceState.getString(STATE_SELECTED_TAB, DetailTab.NOTES.name())));
      viewModel.setNotes(savedInstanceState.getString(STATE_NOTES, ""));
    }

    graphWrapper =
        new GraphWrapper(
            this,
            graphView,
            hrZonesView,
            viewModel::setShowHrZones,
            formatter,
            mDB,
            mID,
            !Sport.isWithoutGps(getSport()));

    setContentView(
        new DetailComposeHost(
                this, viewModel.getUiState(), screenActions, mapView, graphView, hrZonesView)
            .getComposeView());

    getOnBackPressedDispatcher()
        .addCallback(
            this,
            new OnBackPressedCallback(true) {
              @Override
              public void handleOnBackPressed() {
                if (uploading) {
                  // Ignore while uploading
                  return;
                }
                if (mode == MODE_SAVE) {
                  resumeActivity();
                } else {
                  finish();
                }
              }
            });
  }

  private int getSport() {
    return viewModel.getUiState().getValue().getSport();
  }

  private void confirm(String title, Runnable onConfirmed) {
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setMessage(org.runnerup.common.R.string.Are_you_sure)
        .setPositiveButton(
            org.runnerup.common.R.string.Yes,
            (dialog, which) -> {
              dialog.dismiss();
              onConfirmed.run();
            })
        .setNegativeButton(
            org.runnerup.common.R.string.No,
            // Do nothing but close the dialog
            (dialog, which) -> dialog.dismiss())
        .show();
  }

  private final DetailScreenActions screenActions =
      new DetailScreenActions() {
        @Override
        public void onBack() {
          // Same as the up button of an action bar
          onSupportNavigateUp();
        }

        @Override
        public void onShare() {
          shareActivity();
        }

        @Override
        public void onEdit() {
          viewModel.setEdit(true);
          requery();
        }

        @Override
        public void onRecompute() {
          confirm(
              getString(org.runnerup.common.R.string.Recompute_activity),
              () -> {
                new ActivityCleaner().recompute(mDB, mID);
                finish();
              });
        }

        @Override
        public void onSimplify() {
          confirm(
              getString(org.runnerup.common.R.string.path_simplification_menu),
              () -> {
                PathSimplifier simplifier = new PathSimplifier(DetailActivity.this);
                ArrayList<String> ids = simplifier.getNoisyLocationIDsAsStrings(mDB, mID);
                ActivityCleaner.deleteLocations(mDB, ids);
                new ActivityCleaner().recompute(mDB, mID);
                finish();
              });
        }

        @Override
        public void onDelete() {
          confirm(
              getString(org.runnerup.common.R.string.Delete_activity),
              () -> {
                DBHelper.deleteActivity(mDB, mID);
                setResult(RESULT_OK);
                finish();
              });
        }

        @Override
        public void onTabSelected(@NonNull DetailTab tab) {
          viewModel.selectTab(tab);
        }

        @Override
        public void onSportSelected(int sport) {
          headerData.put(DB.ACTIVITY.SPORT, sport);
          viewModel.setSport(sport);
          graphWrapper.setUseDistanceAsX(!Sport.isWithoutGps(sport));
        }

        @Override
        public void onManualDistanceChanged(long meters) {
          headerData.put(DB.ACTIVITY.DISTANCE, (double) meters);
          updateTotals();
        }

        @Override
        public void onNotesChanged(@NonNull String notes) {
          viewModel.setNotes(notes);
        }

        @Override
        public void onUploadSelected(@NonNull String name, boolean selected) {
          if (selected) {
            pendingSynchronizers.add(name);
          } else {
            pendingSynchronizers.remove(name);
          }
          viewModel.setUploadSelected(name, selected);
        }

        @Override
        public void onClearUpload(@NonNull String name) {
          confirm(
              "Clear upload for " + name,
              () -> {
                syncManager.clearUpload(name, mID);
                requery();
              });
        }

        @Override
        public void onOpenUpload(@NonNull String name) {
          openUpload(name);
        }

        @Override
        public void onConfigureAccounts() {
          accountListLauncher.launch(new Intent(DetailActivity.this, AccountListActivity.class));
        }

        @Override
        public void onResumeClick() {
          resumeActivity();
        }

        @Override
        public void onUploadClick() {
          if (uploading) {
            // A second tap before the dialog is shown would upload the activity twice
            return;
          }
          uploading = true;
          syncManager.startUploading(
              (synchronizerName, status) -> {
                uploading = false;
                requery();
              },
              pendingSynchronizers,
              mID);
        }

        @Override
        public void onSaveClick() {
          save();
        }

        @Override
        public void onDiscardClick() {
          confirm(
              getString(org.runnerup.common.R.string.Discard),
              () -> {
                setResult(RESULT_CANCELED);
                finish();
              });
        }
      };

  @Override
  public void onResume() {
    super.onResume();
    if (mapWrapper != null) {
      mapWrapper.onResume();
    }
  }

  @Override
  public void onStart() {
    super.onStart();
    if (mapWrapper != null) {
      mapWrapper.onStart();
    }
  }

  @Override
  public void onStop() {
    super.onStop();
    if (mapWrapper != null) {
      mapWrapper.onStop();
    }
  }

  @Override
  public void onPause() {
    super.onPause();
    if (mapWrapper != null) {
      mapWrapper.onPause();
    }
  }

  @Override
  public void onSaveInstanceState(@NonNull Bundle outState) {
    super.onSaveInstanceState(outState);
    DetailUiState state = viewModel.getUiState().getValue();
    outState.putString(STATE_SELECTED_TAB, state.getSelectedTab().name());
    outState.putString(STATE_NOTES, state.getNotes());
    if (mapWrapper != null) {
      mapWrapper.onSaveInstanceState(outState);
    }
  }

  @Override
  public void onLowMemory() {
    super.onLowMemory();
    if (mapWrapper != null) {
      mapWrapper.onLowMemory();
    }
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    DBHelper.closeDB(mDB);
    syncManager.close();
    if (mapWrapper != null) {
      mapWrapper.onDestroy();
    }
  }

  private void requery() {
    {
      /*
       * Laps
       */
      String[] from =
          new String[] {
            "_id",
            DB.LAP.LAP,
            DB.LAP.INTENSITY,
            DB.LAP.TIME,
            DB.LAP.DISTANCE,
            DB.LAP.PLANNED_TIME,
            DB.LAP.PLANNED_DISTANCE,
            DB.LAP.PLANNED_PACE,
            DB.LAP.AVG_HR
          };

      Cursor c =
          mDB.query(
              DB.LAP.TABLE, from, DB.LAP.ACTIVITY + " == " + mID, null, null, null, "_id", null);

      laps = DBHelper.toArray(c);
      c.close();
      viewModel.setLaps(laps, formatter, getResources());
    }

    {
      /*
       * Accounts/reports
       */
      String sql =
          "SELECT DISTINCT "
              + "  acc._id, "
              + ("  acc." + DB.ACCOUNT.NAME + ", ")
              + ("  acc." + DB.ACCOUNT.FLAGS + ", ")
              + ("  acc." + DB.ACCOUNT.AUTH_CONFIG + ", ")
              + ("  acc." + DB.ACCOUNT.FORMAT + ", ")
              + ("  rep._id as repid, ")
              + ("  rep." + DB.EXPORT.ACCOUNT + ", ")
              + ("  rep." + DB.EXPORT.ACTIVITY + ", ")
              + ("  rep." + DB.EXPORT.EXTERNAL_ID + ", ")
              + ("  rep." + DB.EXPORT.STATUS)
              + (" FROM " + DB.ACCOUNT.TABLE + " acc ")
              + (" LEFT OUTER JOIN " + DB.EXPORT.TABLE + " rep ")
              + (" ON ( acc._id = rep." + DB.EXPORT.ACCOUNT)
              + ("     AND rep." + DB.EXPORT.ACTIVITY + " = " + mID + " )");

      Cursor c = mDB.rawQuery(sql, null);
      alreadySynched.clear();
      synchedExternalId.clear();
      pendingSynchronizers.clear();
      reports.clear();
      if (c.moveToFirst()) {
        do {
          ContentValues tmp = DBHelper.get(c);
          Synchronizer synchronizer = syncManager.add(tmp);
          // Note: Show all configured accounts (also those are not currently enabled)
          // Uploaded but removed accounts are not displayed
          if (synchronizer == null
              || !synchronizer.checkSupport(Feature.UPLOAD)
              || !synchronizer.isConfigured()) {
            continue;
          }

          String name = tmp.getAsString(DB.ACCOUNT.NAME);
          reports.add(tmp);
          if (tmp.containsKey("repid")) {
            alreadySynched.add(name);
            if (tmp.containsKey(DB.EXPORT.STATUS)
                && tmp.getAsInteger(DB.EXPORT.STATUS)
                    == Synchronizer.ExternalIdStatus.getInt(Synchronizer.ExternalIdStatus.OK)) {
              String url =
                  syncManager
                      .getSynchronizerByName(name)
                      .getActivityUrl(synchedExternalId.get(name));
              if (url != null) {
                synchedExternalId.put(name, tmp.getAsString(DB.EXPORT.EXTERNAL_ID));
              }
            }
          } else if (tmp.containsKey(DB.ACCOUNT.FLAGS)
              && Bitfield.test(tmp.getAsLong(DB.ACCOUNT.FLAGS), DB.ACCOUNT.FLAG_UPLOAD)) {
            pendingSynchronizers.add(name);
          }
        } while (c.moveToNext());
      }
      c.close();
    }

    ArrayList<UploadRowState> uploads = new ArrayList<>();
    for (ContentValues report : reports) {
      String name = report.getAsString(DB.ACCOUNT.NAME);
      uploads.add(
          new UploadRowState(
              name,
              /* uploaded= */ alreadySynched.contains(name),
              /* selected= */ pendingSynchronizers.contains(name),
              /* hasLink= */ synchedExternalId.containsKey(name)));
    }
    viewModel.setUploads(uploads);
  }

  private void fillHeaderData() {
    // Fields from the database (projection)
    // Must include the _id column for the adapter to work
    String[] from =
        new String[] {
          DB.ACTIVITY.START_TIME,
          DB.ACTIVITY.DISTANCE,
          DB.ACTIVITY.TIME,
          DB.ACTIVITY.COMMENT,
          DB.ACTIVITY.SPORT
        };

    Cursor c = mDB.query(DB.ACTIVITY.TABLE, from, "_id == " + mID, null, null, null, null, null);
    c.moveToFirst();
    ContentValues tmp = DBHelper.get(c);
    c.close();

    if (tmp.containsKey(DB.ACTIVITY.START_TIME)) {
      long st = tmp.getAsLong(DB.ACTIVITY.START_TIME);
      mStartTime = st;
      String title = formatter.formatDateTime(st);
      setTitle(title);
      viewModel.setTitle(title);
    }

    if (tmp.containsKey(DB.ACTIVITY.COMMENT)) {
      viewModel.setNotes(tmp.getAsString(DB.ACTIVITY.COMMENT));
    }

    if (tmp.containsKey(DB.ACTIVITY.SPORT)) {
      viewModel.setSport(tmp.getAsInteger(DB.ACTIVITY.SPORT));
    }

    headerData = tmp;
    updateTotals();
  }

  private void updateTotals() {
    viewModel.setTotals(
        headerData.getAsDouble(DB.ACTIVITY.DISTANCE),
        headerData.getAsLong(DB.ACTIVITY.TIME),
        formatter,
        getResources());
  }

  private void saveActivity() {
    ContentValues tmp = headerData;
    tmp.put(DB.ACTIVITY.COMMENT, viewModel.getUiState().getValue().getNotes());
    tmp.put(DB.ACTIVITY.SPORT, getSport());
    String[] whereArgs = {Long.toString(mID)};
    mDB.update(DB.ACTIVITY.TABLE, tmp, "_id = ?", whereArgs);

    // path simplification (reduce resolution of location entries in database)
    try {
      PathSimplifier simplifier = PathSimplifier.getPathSimplifierForSave(this);
      if (simplifier != null) {
        ArrayList<String> ids = simplifier.getNoisyLocationIDsAsStrings(mDB, mID);
        ActivityCleaner.deleteLocations(mDB, ids);
        (new ActivityCleaner()).recompute(mDB, mID);
      }
    } catch (Exception e) {
      Log.e(getClass().getName(), "Failed to simplify path: " + e.getMessage());
    }
  }

  private void openUpload(String name) {
    if (synchedExternalId.containsKey(name) && !TextUtils.isEmpty(synchedExternalId.get(name))) {
      String url =
          syncManager.getSynchronizerByName(name).getActivityUrl(synchedExternalId.get(name));
      if (url != null) {
        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        startActivity(browserIntent);
      }
    }
  }

  private void save() {
    saveActivity();
    if (mode == MODE_DETAILS) {
      viewModel.setEdit(false);
      requery();
      return;
    }
    uploading = true;
    syncManager.startUploading(
        (synchronizerName, status) -> {
          uploading = false;
          final Intent returnIntent = new Intent();
          if (Sport.hasManualDistance(getSport())) {
            returnIntent.putExtra("MANUAL_DISTANCE", headerData.getAsDouble(DB.ACTIVITY.DISTANCE));
          }
          setResult(RESULT_OK, returnIntent);
          finish();
        },
        pendingSynchronizers,
        mID);
  }

  private void resumeActivity() {
    setResult(RESULT_FIRST_USER);
    finish();
  }

  private void shareActivity() {
    final int[] which = {
      1 // TODO preselect tcx - choice should be remembered
    };
    final CharSequence[] items = {"gpx", "tcx"};
    new AlertDialog.Builder(this)
        .setTitle(getString(org.runnerup.common.R.string.Share_activity))
        .setPositiveButton(
            org.runnerup.common.R.string.OK,
            (dialog, w) -> {
              if (which[0] == -1) {
                dialog.dismiss();
                return;
              }

              final CharSequence fmt = items[which[0]];
              final String actType = Sport.textOf(getResources(), getSport());
              final Uri uri =
                  Uri.parse(
                      "content://"
                          + ActivityProvider.AUTHORITY
                          + "/"
                          + fmt
                          + "/"
                          + mID
                          + "/"
                          + FileNameHelper.getExportFileName(mStartTime, actType)
                          + fmt);
              final Intent intent =
                  new Intent(Intent.ACTION_SEND)
                      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                      .setType(fmt.equals("tcx") ? TCX_MIME : GPX_MIME)
                      .putExtra(Intent.EXTRA_STREAM, uri);
              startActivity(
                  Intent.createChooser(
                      intent, getString(org.runnerup.common.R.string.Share_activity)));
            })
        .setNegativeButton(
            org.runnerup.common.R.string.Cancel,
            (dialog, which1) -> {
              // Do nothing but close the dialog
              dialog.dismiss();
            })
        .setSingleChoiceItems(items, which[0], (dialog, w) -> which[0] = w)
        .show();
  }
}
