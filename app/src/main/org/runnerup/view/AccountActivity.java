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

import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.Window;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;
import org.runnerup.R;
import org.runnerup.common.util.Constants;
import org.runnerup.db.DBHelper;
import org.runnerup.export.FileSynchronizer;
import org.runnerup.export.RunnerUpLiveSynchronizer;
import org.runnerup.export.SyncManager;
import org.runnerup.export.Synchronizer;
import org.runnerup.util.Bitfield;
import org.runnerup.workout.FileFormats;

public class AccountActivity extends AppCompatActivity implements Constants {
  private String mSynchronizerName = null;
  private SQLiteDatabase mDB = null;

  private long flags;
  private SyncManager syncManager = null;
  private AccountViewModel viewModel = null;

  private final AccountScreenActions screenActions =
      new AccountScreenActions() {
        @Override
        public void onNavigateUp() {
          // Same as the up button of an action bar
          onSupportNavigateUp();
        }

        @Override
        public void onOpenUrl(@NonNull String url) {
          openUrl(url);
        }

        @Override
        public void onLiveAddressChanged(@NonNull String address) {
          viewModel.setLiveAddress(address);
        }

        @Override
        public void onAutomaticUploadChanged(boolean enabled) {
          viewModel.setAutomaticUpload(enabled);
          saveFlag(DB.ACCOUNT.FLAG_UPLOAD, enabled);
        }

        @Override
        public void onFormatChanged(@NonNull FileFormats.Format format, boolean enabled) {
          saveFormat(format, enabled);
        }

        @Override
        public void onLiveChanged(boolean enabled) {
          viewModel.setLive(enabled);
          saveFlag(DB.ACCOUNT.FLAG_LIVE, enabled);
        }

        @Override
        public void onClearUploads() {
          clearUploads();
        }

        @Override
        public void onUpload() {
          openUploads(SyncManager.SyncMode.UPLOAD);
        }

        @Override
        public void onDownload() {
          openUploads(SyncManager.SyncMode.DOWNLOAD);
        }

        @Override
        public void onDisconnect() {
          disconnect();
        }

        @Override
        public void onOk() {
          saveLiveAddress();
          finish();
        }
      };

  private final ActivityResultLauncher<Intent> uploadActivityLauncher =
      registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {});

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

    mDB = DBHelper.getReadableDatabase(this);
    syncManager = new SyncManager(this);
    viewModel = new ViewModelProvider(this).get(AccountViewModel.class);
    fillData();

    setContentView(
        new AccountComposeHost(this, viewModel.getUiState(), screenActions).getComposeView());
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    DBHelper.closeDB(mDB);
    syncManager.close();
  }

  private void fillData() {
    // Fields from the database (projection)
    String[] from =
        new String[] {
          "_id", DB.ACCOUNT.NAME, DB.ACCOUNT.FLAGS, DB.ACCOUNT.FORMAT, DB.ACCOUNT.AUTH_CONFIG
        };

    String[] args = {mSynchronizerName};
    ContentValues values;
    try (Cursor c =
        mDB.query(DB.ACCOUNT.TABLE, from, DB.ACCOUNT.NAME + " = ?", args, null, null, null)) {
      if (!c.moveToFirst()) {
        return;
      }
      values = DBHelper.get(c);
    }
    Synchronizer synchronizer = syncManager.add(values);
    flags = values.getAsLong(DB.ACCOUNT.FLAGS);
    if (synchronizer == null) {
      return;
    }

    String url =
        TextUtils.isEmpty(synchronizer.getPublicUrl()) ? null : synchronizer.getPublicUrl();
    boolean isFile = synchronizer.getName().equals(FileSynchronizer.NAME);
    boolean showIcon = synchronizer.getIconId() != 0 && !isFile;
    viewModel.setAccount(
        new AccountUiState(
            showIcon || url == null ? synchronizer.getName() : url,
            showIcon ? synchronizer.getIconId() : null,
            // FileSynchronizer: SDK 24 requires the file URI to be handled as FileProvider
            // Something like OI File Manager is needed too
            isFile ? null : url,
            synchronizer.getName().equals(RunnerUpLiveSynchronizer.NAME) ? getLiveAddress() : null,
            synchronizer.checkSupport(Synchronizer.Feature.UPLOAD)
                ? Bitfield.test(flags, DB.ACCOUNT.FLAG_UPLOAD)
                : null,
            synchronizer.checkSupport(Synchronizer.Feature.FILE_FORMAT)
                ? new FileFormatSelection(
                    new FileFormats(values.getAsString(DB.ACCOUNT.FORMAT)).toString())
                : null,
            synchronizer.checkSupport(Synchronizer.Feature.LIVE)
                ? Bitfield.test(flags, DB.ACCOUNT.FLAG_LIVE)
                : null,
            synchronizer.checkSupport(Synchronizer.Feature.ACTIVITY_LIST)
                && synchronizer.checkSupport(Synchronizer.Feature.GET_ACTIVITY)));
  }

  private String getLiveAddress() {
    final String POST_URL = "http://weide.devsparkles.se/api/Resource/";
    return PreferenceManager.getDefaultSharedPreferences(this)
        .getString(getString(R.string.pref_runneruplive_serveradress), POST_URL);
  }

  private void saveLiveAddress() {
    String address = viewModel.getUiState().getValue().getLiveAddress();
    if (address != null) {
      PreferenceManager.getDefaultSharedPreferences(this)
          .edit()
          .putString(getString(R.string.pref_runneruplive_serveradress), address)
          .apply();
    }
  }

  private void clearUploads() {
    new AlertDialog.Builder(AccountActivity.this)
        .setTitle(org.runnerup.common.R.string.Clear_uploads)
        .setMessage(org.runnerup.common.R.string.Clear_uploads_from_phone)
        .setPositiveButton(
            org.runnerup.common.R.string.OK,
            (dialog, which) -> syncManager.clearUploadsByName(callback, mSynchronizerName))
        .setNegativeButton(
            org.runnerup.common.R.string.Cancel,
            // Do nothing but close the dialog
            (dialog, which) -> dialog.dismiss())
        .show();
  }

  private void openUploads(SyncManager.SyncMode mode) {
    final Intent intent = new Intent(AccountActivity.this, UploadActivity.class);
    intent.putExtra("synchronizer", mSynchronizerName);
    intent.putExtra("mode", mode.name());
    uploadActivityLauncher.launch(intent);
  }

  private void openUrl(String url) {
    final Intent intent = new Intent(Intent.ACTION_VIEW).setData(Uri.parse(url));
    try {
      startActivity(intent);
    } catch (Exception e) {
      Log.e(getClass().getName(), "No handler for file intent installed", e);
    }
  }

  private void saveFlag(int flag, boolean enabled) {
    flags = Bitfield.set(flags, flag, enabled);
    ContentValues values = new ContentValues();
    values.put(DB.ACCOUNT.FLAGS, flags);
    updateAccount(values);
  }

  private void saveFormat(FileFormats.Format format, boolean enabled) {
    String formats = viewModel.setFormat(format, enabled);
    if (formats == null) {
      Toast.makeText(this, org.runnerup.common.R.string.File_need_one_format, Toast.LENGTH_SHORT)
          .show();
      return;
    }
    ContentValues values = new ContentValues();
    values.put(DB.ACCOUNT.FORMAT, formats);
    updateAccount(values);
  }

  private void updateAccount(ContentValues values) {
    String[] args = {mSynchronizerName};
    mDB.update(DB.ACCOUNT.TABLE, values, "name = ?", args);
  }

  private void disconnect() {
    final CharSequence[] items = {getString(org.runnerup.common.R.string.Clear_uploads_from_phone)};
    final boolean[] selected = {true};
    new AlertDialog.Builder(AccountActivity.this)
        .setTitle(org.runnerup.common.R.string.Disconnect_account)
        .setPositiveButton(
            org.runnerup.common.R.string.OK,
            (dialog, which) ->
                syncManager.disableSynchronizer(disconnectCallback, mSynchronizerName, selected[0]))
        .setNegativeButton(
            org.runnerup.common.R.string.Cancel,
            // Do nothing but close the dialog
            (dialog, which) -> dialog.dismiss())
        .setMultiChoiceItems(items, selected, (arg0, arg1, arg2) -> selected[arg1] = arg2)
        .show();
  }

  private final SyncManager.Callback callback = (synchronizerName, status) -> {};

  private final SyncManager.Callback disconnectCallback = (synchronizerName, status) -> finish();
}
