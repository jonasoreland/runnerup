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

import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.util.Log;
import android.view.Window;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import java.util.ArrayList;
import java.util.List;
import org.runnerup.common.util.Constants;
import org.runnerup.db.DBHelper;
import org.runnerup.db.entities.ActivityEntity;
import org.runnerup.export.FileSynchronizer;
import org.runnerup.export.SyncManager;
import org.runnerup.export.Synchronizer;
import org.runnerup.export.Synchronizer.Status;
import org.runnerup.util.Formatter;
import org.runnerup.util.SyncActivityItem;

public class UploadActivity extends AppCompatActivity implements Constants {

  private String mSynchronizerName = null;
  private SyncManager.SyncMode syncMode = SyncManager.SyncMode.UPLOAD;
  private SyncManager syncManager = null;

  private SQLiteDatabase mDB = null;
  private UploadViewModel viewModel = null;
  private final List<SyncActivityItem> allSyncActivities = new ArrayList<>();

  private boolean fetching = false;
  private final StringBuffer cancelSync = new StringBuffer();
  private final ActivityResultLauncher<Intent> detailActivityLauncher =
      registerForActivityResult(
          new ActivityResultContracts.StartActivityForResult(), result -> fillData());

  private final UploadScreenActions screenActions =
      new UploadScreenActions() {
        @Override
        public void onActivityClick(long id) {
          Intent intent = new Intent(UploadActivity.this, DetailActivity.class);
          intent.putExtra("ID", id);
          intent.putExtra("mode", "details");
          detailActivityLauncher.launch(intent);
        }

        @Override
        public void onActivityChecked(int index, boolean checked) {
          allSyncActivities.get(index).setSkipFlag(!checked);
          requery();
        }

        @Override
        public void onSelectAll() {
          selectAll();
        }

        @Override
        public void onClearAll() {
          clearAll();
        }

        @Override
        public void onSync() {
          syncSelected();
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

    Intent intent = getIntent();
    mSynchronizerName = intent.getStringExtra("synchronizer");
    syncMode = SyncManager.SyncMode.valueOf(intent.getStringExtra("mode"));

    mDB = DBHelper.getReadableDatabase(this);
    syncManager = new SyncManager(this);
    viewModel = new ViewModelProvider(this).get(UploadViewModel.class);

    setContentView(
        new UploadComposeHost(this, viewModel.getUiState(), new Formatter(this), screenActions)
            .getComposeView());

    fillData();

    // synchronizer initialized in fillData() for DOWNLOAD only
    Synchronizer synchronizer = syncManager.getSynchronizerByName(mSynchronizerName);
    boolean hasIcon = synchronizer != null && synchronizer.getIconId() != 0;
    viewModel.setSynchronizer(mSynchronizerName, hasIcon ? synchronizer.getIconId() : null);

    getOnBackPressedDispatcher()
        .addCallback(
            this,
            new OnBackPressedCallback(true) {
              @Override
              public void handleOnBackPressed() {
                if (fetching) {
                  cancelSync.append("1");
                  return;
                }

                finish();
              }
            });
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    DBHelper.closeDB(mDB);
    syncManager.close();
  }

  private void fillData() {
    if (syncMode.equals(SyncManager.SyncMode.DOWNLOAD)) {
      syncManager.load(mSynchronizerName);
      syncManager.loadActivityList(
          allSyncActivities,
          mSynchronizerName,
          (synchronizerName, status) -> {
            filterAlreadyPresentActivities();
            requery();
          });
    } else {
      // Fields from the database (projection)
      final String[] from =
          new String[] {
            DB.PRIMARY_KEY,
            DB.ACTIVITY.START_TIME,
            DB.ACTIVITY.DISTANCE,
            DB.ACTIVITY.TIME,
            DB.ACTIVITY.SPORT
          };
      String[] args = {mSynchronizerName};
      final String w =
          "NOT EXISTS (SELECT 1 FROM "
              + DB.EXPORT.TABLE
              + " r,"
              + DB.ACCOUNT.TABLE
              + " a WHERE "
              + "r."
              + DB.EXPORT.ACTIVITY
              + " = "
              + DB.ACTIVITY.TABLE
              + "._id "
              + " AND r."
              + DB.EXPORT.ACCOUNT
              + " = a."
              + "_id"
              + " AND a."
              + DB.ACCOUNT.NAME
              + " = ?)";

      Cursor c =
          mDB.query(
              DB.ACTIVITY.TABLE,
              from,
              " deleted == 0 AND " + w,
              args,
              null,
              null,
              "_id desc",
              null);
      allSyncActivities.clear();
      int i = 0;
      final int maxUpload = 10;
      if (c.moveToFirst()) {
        do {
          ActivityEntity ac = new ActivityEntity(c);
          SyncActivityItem ai = new SyncActivityItem(ac);
          // Limit default to upload, except for local
          if (!mSynchronizerName.contentEquals(FileSynchronizer.NAME) && i++ >= maxUpload) {
            ai.setSkipFlag(true);
          }
          allSyncActivities.add(ai);
        } while (c.moveToNext());
      }
      c.close();
      requery();
    }
  }

  private void filterAlreadyPresentActivities() {
    List<SyncActivityItem> presentActivities = new ArrayList<>();
    final String[] from =
        new String[] {
          DB.PRIMARY_KEY,
          DB.ACTIVITY.START_TIME,
          DB.ACTIVITY.DISTANCE,
          DB.ACTIVITY.TIME,
          DB.ACTIVITY.SPORT
        };

    Cursor c =
        mDB.query(DB.ACTIVITY.TABLE, from, " deleted = 0", null, null, null, "_id desc", null);

    if (c.moveToFirst()) {
      do {
        ActivityEntity av = new ActivityEntity(c);
        SyncActivityItem ai = new SyncActivityItem(av);
        presentActivities.add(ai);
      } while (c.moveToNext());
    }
    c.close();

    for (SyncActivityItem toDown : allSyncActivities) {
      for (SyncActivityItem present : presentActivities) {
        if (toDown.isSimilarTo(present)) {
          toDown.setPresentFlag(Boolean.TRUE);
          toDown.setSkipFlag(Boolean.FALSE);
          break;
        }
      }
    }
  }

  private void requery() {
    viewModel.setActivities(allSyncActivities, syncMode);
  }

  private void syncSelected() {
    List<SyncActivityItem> selected = getSelectedActivities();
    if (selected.isEmpty()) {
      return;
    }
    Log.i(Constants.LOG, "Start " + syncMode + " of " + selected.size());
    fetching = true;
    cancelSync.delete(0, cancelSync.length());
    syncManager.syncActivities(syncMode, syncCallback, mSynchronizerName, selected, cancelSync);
  }

  private List<SyncActivityItem> getSelectedActivities() {
    List<SyncActivityItem> selected = new ArrayList<>();
    for (SyncActivityItem tmp : allSyncActivities) {
      if (tmp.synchronize(syncMode)) selected.add(tmp);
    }
    return selected;
  }

  private final SyncManager.Callback syncCallback =
      (synchronizerName, status) -> {
        fetching = false;
        if (cancelSync.length() > 0 || status == Status.CANCEL) {
          finish();
          return;
        }
        if (syncMode.equals(SyncManager.SyncMode.UPLOAD)) {
          fillData();
        } else {
          filterAlreadyPresentActivities();
          requery();
        }
      };

  private void clearAll() {
    for (SyncActivityItem tmp : allSyncActivities) {
      if (tmp.isRelevantForSynch(syncMode)) {
        tmp.setSkipFlag(Boolean.TRUE);
      }
    }
    requery();
  }

  private void selectAll() {
    int i = 0;
    final int maxUpload = 30;
    for (SyncActivityItem ai : allSyncActivities) {
      if (ai.isRelevantForSynch(syncMode)) {
        // Limit uploads by default, to not overload services (even if action is not all)
        Boolean upload = mSynchronizerName.contentEquals(FileSynchronizer.NAME) || i++ < maxUpload;
        ai.setSkipFlag(!upload);
      }
    }
    requery();
  }
}
