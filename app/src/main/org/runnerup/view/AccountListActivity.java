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

import static org.runnerup.util.NetworkUtils.isNetworkAvailable;

import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.Window;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.loader.app.LoaderManager;
import androidx.loader.app.LoaderManager.LoaderCallbacks;
import androidx.loader.content.Loader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.runnerup.common.util.Constants;
import org.runnerup.db.DBHelper;
import org.runnerup.export.SyncManager;
import org.runnerup.export.Synchronizer;
import org.runnerup.export.Synchronizer.Status;
import org.runnerup.util.Bitfield;
import org.runnerup.util.SimpleCursorLoader;

public class AccountListActivity extends AppCompatActivity
    implements Constants, LoaderCallbacks<Cursor> {

  private SQLiteDatabase mDB = null;
  private SyncManager mSyncManager = null;
  private AccountListViewModel viewModel = null;

  private final AccountListScreenActions screenActions =
      new AccountListScreenActions() {
        @Override
        public void onNavigateUp() {
          // Same as the up button of an action bar
          onSupportNavigateUp();
        }

        @Override
        public void onAccountClick(@NonNull String name) {
          configureAccount(name);
        }

        @Override
        public void onAutomaticUploadChanged(@NonNull String name, boolean enabled) {
          setFlag(name, DB.ACCOUNT.FLAG_UPLOAD, enabled);
          viewModel.setAutomaticUpload(name, enabled);
        }

        @Override
        public void onToggleShowsDisabled() {
          viewModel.toggleShowsDisabled();
          reload();
        }
      };

  private final ActivityResultLauncher<Intent> authLauncher =
      registerForActivityResult(
          new ActivityResultContracts.StartActivityForResult(),
          result -> {
            mSyncManager.onActivityResult(
                SyncManager.CONFIGURE_REQUEST, result.getResultCode(), result.getData());
            reload();
          });

  private final ActivityResultLauncher<Intent> editAccountLauncher =
      registerForActivityResult(
          new ActivityResultContracts.StartActivityForResult(),
          result -> {
            mSyncManager.clear();
            reload();
          });

  /** Called when the activity is first created. */
  @Override
  public void onCreate(Bundle savedInstanceState) {
    EdgeToEdge.enable(this);
    Window window = getWindow();
    WindowCompat.getInsetsController(window, window.getDecorView())
        .setAppearanceLightStatusBars(false);
    super.onCreate(savedInstanceState);

    viewModel = new ViewModelProvider(this).get(AccountListViewModel.class);
    setContentView(
        new AccountListComposeHost(this, viewModel.getUiState(), screenActions).getComposeView());

    mDB = DBHelper.getReadableDatabase(this);
    mSyncManager = new SyncManager(this);
    mSyncManager.setAuthLauncher(authLauncher);
    LoaderManager.getInstance(this).initLoader(0, null, this);
  }

  private void reload() {
    LoaderManager.getInstance(this).restartLoader(0, null, this);
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    DBHelper.closeDB(mDB);
    mSyncManager.close();
  }

  @NonNull
  @Override
  public Loader<Cursor> onCreateLoader(int arg0, Bundle arg1) {
    String[] from =
        new String[] {
          "_id", DB.ACCOUNT.NAME, DB.ACCOUNT.AUTH_CONFIG, DB.ACCOUNT.FORMAT, DB.ACCOUNT.FLAGS
        };
    String showDisabled = null;
    if (!viewModel.getUiState().getValue().getShowsDisabled()) {
      showDisabled = DB.ACCOUNT.ENABLED + "==1 or " + DB.ACCOUNT.AUTH_CONFIG + " is not null";
    }

    return new SimpleCursorLoader(
        this,
        mDB,
        DB.ACCOUNT.TABLE,
        from,
        showDisabled,
        null,
        DB.ACCOUNT.AUTH_CONFIG
            + " is null, "
            + DB.ACCOUNT.NAME
            + " collate nocase,"
            + DB.ACCOUNT.ENABLED
            + " desc ");
  }

  @Override
  public void onLoadFinished(@NonNull Loader<Cursor> arg0, Cursor cursor) {
    List<AccountItem> accounts = new ArrayList<>();
    cursor.moveToPosition(-1);
    while (cursor.moveToNext()) {
      accounts.add(getAccount(DBHelper.get(cursor)));
    }
    viewModel.setAccounts(accounts);
  }

  @Override
  public void onLoaderReset(@NonNull Loader<Cursor> arg0) {
    viewModel.setAccounts(Collections.emptyList());
  }

  private AccountItem getAccount(ContentValues values) {
    final String name = values.getAsString(DB.ACCOUNT.NAME);
    final Synchronizer synchronizer = mSyncManager.add(values);
    if (synchronizer == null) {
      return new AccountItem(name, false, false, null, null, null);
    }

    final boolean configured = synchronizer.isConfigured();
    final int icon = synchronizer.getIconId();
    Boolean automaticUpload = null;
    if (configured && synchronizer.checkSupport(Synchronizer.Feature.UPLOAD)) {
      automaticUpload = Bitfield.test(values.getAsLong(DB.ACCOUNT.FLAGS), DB.ACCOUNT.FLAG_UPLOAD);
    }
    return new AccountItem(
        name,
        /* isSupported= */ true,
        configured,
        icon == 0 ? null : icon,
        synchronizer.getColorId(),
        automaticUpload);
  }

  private void configureAccount(String name) {
    // Check network connection #1082
    if (!isNetworkAvailable(this)) {
      Toast.makeText(
              this, org.runnerup.common.R.string.check_internet_connection, Toast.LENGTH_LONG)
          .show();
      return;
    }
    final Synchronizer synchronizer = mSyncManager.getSynchronizerByName(name);
    if (synchronizer == null) {
      return;
    }
    if (synchronizer.isConfigured()) {
      startActivity(name, true);
    } else {
      mSyncManager.connect(callback, name);
    }
  }

  private void setFlag(String synchronizerName, int flag, boolean val) {
    if (val) {
      long bitval = (1L << flag);
      mDB.execSQL(
          "update "
              + DB.ACCOUNT.TABLE
              + " set "
              + DB.ACCOUNT.FLAGS
              + " = ( "
              + DB.ACCOUNT.FLAGS
              + "|"
              + bitval
              + ") where "
              + DB.ACCOUNT.NAME
              + " = ?",
          new Object[] {synchronizerName});
    } else {
      long mask = ~(long) (1L << flag);
      mDB.execSQL(
          "update "
              + DB.ACCOUNT.TABLE
              + " set "
              + DB.ACCOUNT.FLAGS
              + " = ( "
              + DB.ACCOUNT.FLAGS
              + "&"
              + mask
              + ") where "
              + DB.ACCOUNT.NAME
              + " = ?",
          new Object[] {synchronizerName});
    }
  }

  private final SyncManager.Callback callback =
      (synchronizerName, status) -> {
        if (status == Status.OK) {
          startActivity(synchronizerName, false);
        }
      };

  private void startActivity(String synchronizerName, boolean edit) {
    Intent intent = new Intent(AccountListActivity.this, AccountActivity.class);
    intent.putExtra("synchronizer", synchronizerName);
    // intent.putExtra("edit", edit);
    editAccountLauncher.launch(intent);
  }
}
