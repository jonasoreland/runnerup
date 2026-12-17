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
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.CompoundButton.OnCheckedChangeListener;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.view.WindowCompat;
import androidx.preference.PreferenceManager;
import java.util.ArrayList;
import org.json.JSONException;
import org.json.JSONObject;
import org.runnerup.R;
import org.runnerup.common.util.Constants;
import org.runnerup.db.DBHelper;
import org.runnerup.export.FileSynchronizer;
import org.runnerup.export.GitHubSynchronizer;
import org.runnerup.export.RunnerUpLiveSynchronizer;
import org.runnerup.export.SyncManager;
import org.runnerup.export.Synchronizer;
import org.runnerup.util.Bitfield;
import org.runnerup.util.ViewUtil;
import org.runnerup.widget.WidgetUtil;
import org.runnerup.workout.FileFormats;

public class AccountActivity extends AppCompatActivity implements Constants {
  private String mSynchronizerName = null;
  private SQLiteDatabase mDB = null;
  private final ArrayList<Cursor> mCursors = new ArrayList<>();

  private long flags;
  private FileFormats format;
  private SyncManager syncManager = null;
  private EditText mRunnerUpLiveApiAddress = null;
  private JSONObject mGitHubAuthConfig = null;
  private EditText mGitHubRepo = null;
  private EditText mGitHubDirectory = null;
  private EditText mGitHubToken = null;
  private CheckBox mGitHubNewBranch = null;
  private EditText mGitHubBranchPrefix = null;
  private TableRow mGitHubBranchPrefixRow = null;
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
    setContentView(R.layout.account);

    WidgetUtil.addLegacyOverflowButton(window);

    Intent intent = getIntent();
    mSynchronizerName = intent.getStringExtra("synchronizer");

    mDB = DBHelper.getReadableDatabase(this);
    syncManager = new SyncManager(this);
    fillData();

    Synchronizer synchronizer = syncManager.getSynchronizerByName(mSynchronizerName);
    if (synchronizer == null) {
      return;
    }

    {
      Button btn = findViewById(R.id.ok_account_button);
      btn.setOnClickListener(okButtonClick);
    }

    {
      Button btn = findViewById(R.id.account_upload_button);
      btn.setOnClickListener(uploadButtonClick);
    }

    {
      Button btn = findViewById(R.id.account_download_button);
      if (synchronizer.checkSupport(Synchronizer.Feature.ACTIVITY_LIST)
          && synchronizer.checkSupport(Synchronizer.Feature.GET_ACTIVITY)) {
        btn.setOnClickListener(downloadButtonClick);
      } else {
        btn.setVisibility(View.GONE);
      }
    }

    {
      Button btn = findViewById(R.id.disconnect_account_button);
      btn.setOnClickListener(disconnectButtonClick);
    }

    ViewUtil.Insets(findViewById(R.id.account_rootview), false);
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    for (Cursor c : mCursors) {
      c.close();
    }
    DBHelper.closeDB(mDB);
    mCursors.clear();
    syncManager.close();
  }

  private void fillData() {
    // Fields from the database (projection)
    // Must include the _id column for the adapter to work
    String[] from =
        new String[] {
          "_id", DB.ACCOUNT.NAME, DB.ACCOUNT.FLAGS, DB.ACCOUNT.FORMAT, DB.ACCOUNT.AUTH_CONFIG
        };

    String[] args = {mSynchronizerName};
    Cursor c = mDB.query(DB.ACCOUNT.TABLE, from, DB.ACCOUNT.NAME + " = ?", args, null, null, null);

    if (c.moveToFirst()) {
      Synchronizer synchronizer;
      {
        ContentValues tmp = DBHelper.get(c);
        synchronizer = syncManager.add(tmp);
        flags = tmp.getAsLong(DB.ACCOUNT.FLAGS);
        format = new FileFormats(tmp.getAsString(DB.ACCOUNT.FORMAT));
        if (synchronizer == null) {
          return;
        }
      }

      {
        ImageView im = findViewById(R.id.account_icon);
        TextView tv = findViewById(R.id.account_name);
        if (synchronizer.getIconId() == 0 || mSynchronizerName.equals(FileSynchronizer.NAME)) {
          if (!TextUtils.isEmpty(synchronizer.getPublicUrl())) {
            tv.setText(synchronizer.getPublicUrl());
            tv.setTag(synchronizer.getPublicUrl());
            // FileSynchronizer: SDK 24 requires the file URI to be handled as FileProvider
            // Something like OI File Manager is needed too
            if (!synchronizer.getName().equals(FileSynchronizer.NAME)) {
              tv.setOnClickListener(urlButtonClick);
            }
          } else {
            tv.setText(synchronizer.getName());
          }
          im.setVisibility(View.GONE);
          tv.setVisibility(View.VISIBLE);
        } else {
          im.setImageDrawable(AppCompatResources.getDrawable(this, synchronizer.getIconId()));
          if (!TextUtils.isEmpty(synchronizer.getPublicUrl())) {
            im.setTag(synchronizer.getPublicUrl());
            im.setOnClickListener(urlButtonClick);
          }
          im.setVisibility(View.VISIBLE);
          tv.setVisibility(View.GONE);
        }
      }

      if (synchronizer.getName().equals(RunnerUpLiveSynchronizer.NAME)) {
        final SharedPreferences prefs =
            PreferenceManager.getDefaultSharedPreferences(this.getApplicationContext());
        final Resources res = this.getResources();
        final String POST_URL = "http://weide.devsparkles.se/api/Resource/";
        String postUrl =
            prefs.getString(res.getString(R.string.pref_runneruplive_serveradress), POST_URL);

        mRunnerUpLiveApiAddress = new EditText(this.getApplicationContext());
        mRunnerUpLiveApiAddress.setSingleLine();
        mRunnerUpLiveApiAddress.setText(postUrl, TextView.BufferType.EDITABLE);
        addRow(
            getResources().getString(org.runnerup.common.R.string.RunnerUp_live_address) + ":",
            mRunnerUpLiveApiAddress);
      }

      if (synchronizer.getName().equals(GitHubSynchronizer.NAME)) {
        JSONObject authConfig;
        try {
          authConfig = new JSONObject(synchronizer.getAuthConfig());
        } catch (JSONException e) {
          authConfig = new JSONObject();
        }
        mGitHubAuthConfig = authConfig;

        mGitHubRepo = new EditText(this.getApplicationContext());
        mGitHubRepo.setSingleLine();
        mGitHubRepo.setText(authConfig.optString("repo", ""), TextView.BufferType.EDITABLE);
        addRow(
            getResources().getString(org.runnerup.common.R.string.Repository) + ":",
            mGitHubRepo);

        mGitHubToken = new EditText(this.getApplicationContext());
        mGitHubToken.setSingleLine();
        mGitHubToken.setInputType(
            android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        mGitHubToken.setText(authConfig.optString("token", ""), TextView.BufferType.EDITABLE);
        addRow(
            getResources().getString(org.runnerup.common.R.string.Personal_access_token) + ":",
            mGitHubToken);

        mGitHubDirectory = new EditText(this.getApplicationContext());
        mGitHubDirectory.setSingleLine();
        mGitHubDirectory.setText(
            authConfig.optString("directory", "RunnerUp"), TextView.BufferType.EDITABLE);
        addRow(
            getResources().getString(org.runnerup.common.R.string.Directory) + ":",
            mGitHubDirectory);

        mGitHubNewBranch = new CheckBox(this.getApplicationContext());
        mGitHubNewBranch.setChecked(authConfig.optBoolean("new_branch", false));
        addRow(
            getResources().getString(org.runnerup.common.R.string.Create_commit_in_new_branch),
            mGitHubNewBranch);

        mGitHubBranchPrefix = new EditText(this.getApplicationContext());
        mGitHubBranchPrefix.setSingleLine();
        mGitHubBranchPrefix.setText(
            authConfig.optString("branch_prefix", ""), TextView.BufferType.EDITABLE);
        TableLayout table = findViewById(R.id.account_table);
        int rowCount = table.getChildCount();
        addRow(
            getResources().getString(org.runnerup.common.R.string.Branch_name_prefix) + ":",
            mGitHubBranchPrefix);
        mGitHubBranchPrefixRow = (TableRow) table.getChildAt(rowCount);
        mGitHubBranchPrefixRow.setVisibility(
            mGitHubNewBranch.isChecked() ? View.VISIBLE : View.GONE);
        mGitHubNewBranch.setOnCheckedChangeListener(
            (buttonView, isChecked) ->
                mGitHubBranchPrefixRow.setVisibility(isChecked ? View.VISIBLE : View.GONE));
      }

      if (synchronizer.checkSupport(Synchronizer.Feature.UPLOAD)) {
        CheckBox cb = new CheckBox(this);
        cb.setTag(DB.ACCOUNT.FLAG_UPLOAD);
        cb.setChecked(Bitfield.test(flags, DB.ACCOUNT.FLAG_UPLOAD));
        cb.setOnCheckedChangeListener(sendCBChecked);
        cb.setMinimumHeight(48);
        cb.setMinimumWidth(48);
        addRow(getResources().getString(org.runnerup.common.R.string.Automatic_upload), cb);
      } else {
        Button btn = findViewById(R.id.account_upload_button);
        btn.setVisibility(View.GONE);
      }

      if (synchronizer.checkSupport(Synchronizer.Feature.FILE_FORMAT)) {
        // Add file format checkboxes
        addRow(getResources().getString(org.runnerup.common.R.string.File_format), null);
        for (FileFormats.Format f : FileFormats.ALL_FORMATS) {
          CheckBox cb = new CheckBox(this);
          cb.setChecked(format.contains(f));
          cb.setTag(f);
          cb.setOnCheckedChangeListener(sendCBChecked);
          cb.setMinimumHeight(48);
          cb.setMinimumWidth(48);
          addRow(f.getName(), cb);
        }
      }

      if (synchronizer.checkSupport(Synchronizer.Feature.LIVE)) {
        CheckBox cb = new CheckBox(this);
        cb.setTag(DB.ACCOUNT.FLAG_LIVE);
        cb.setChecked(Bitfield.test(flags, DB.ACCOUNT.FLAG_LIVE));
        cb.setOnCheckedChangeListener(sendCBChecked);
        addRow(getResources().getString(org.runnerup.common.R.string.Live), cb);
      }
    }
    mCursors.add(c);
  }

  private void addRow(String string, View btn) {
    TableLayout table = findViewById(R.id.account_table);
    TableRow row = new TableRow(this);
    row.setMinimumHeight(48);
    row.setMinimumWidth(48);
    TextView title = new TextView(this);
    title.setText(string);
    row.addView(title);
    if (btn != null) row.addView(btn);
    table.addView(row);
  }

  @Override
  public boolean onCreateOptionsMenu(Menu menu) {
    getMenuInflater().inflate(R.menu.account_menu, menu);
    return true;
  }

  @Override
  public boolean onOptionsItemSelected(MenuItem item) {
    int id = item.getItemId();
    if (id == R.id.menu_clear_uploads) {
      clearUploadsButtonClick.onClick(null);
    } else if (id == R.id.menu_upload_workouts) {
      uploadButtonClick.onClick(null);
    } else if (id == R.id.menu_disconnect_account) {
      disconnectButtonClick.onClick(null);
    } else if (id == android.R.id.home) {
      return super.onOptionsItemSelected(item);
    }

    return true;
  }

  private final OnClickListener clearUploadsButtonClick =
      new OnClickListener() {
        @Override
        public void onClick(View v) {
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
      };

  private final OnClickListener uploadButtonClick =
      v -> {
        final Intent intent = new Intent(AccountActivity.this, UploadActivity.class);
        intent.putExtra("synchronizer", mSynchronizerName);
        intent.putExtra("mode", SyncManager.SyncMode.UPLOAD.name());
        uploadActivityLauncher.launch(intent);
      };

  private final OnClickListener downloadButtonClick =
      v -> {
        final Intent intent = new Intent(AccountActivity.this, UploadActivity.class);
        intent.putExtra("synchronizer", mSynchronizerName);
        intent.putExtra("mode", SyncManager.SyncMode.DOWNLOAD.name());
        uploadActivityLauncher.launch(intent);
      };

  private final OnClickListener urlButtonClick =
      new OnClickListener() {
        @Override
        public void onClick(View v) {
          final Intent intent =
              new Intent(Intent.ACTION_VIEW).setData(Uri.parse((String) v.getTag()));
          try {
            startActivity(intent);
          } catch (Exception e) {
            Log.e(getClass().getName(), "No handler for file intent installed", e);
          }
        }
      };

  private final OnCheckedChangeListener sendCBChecked =
      new OnCheckedChangeListener() {
        @Override
        public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
          ContentValues tmp = new ContentValues();
          Object flag = buttonView.getTag();
          if (flag instanceof FileFormats.Format) {
            if (isChecked) {
              format.add((FileFormats.Format) flag);
            } else {
              format.remove((FileFormats.Format) flag);
              // At least one format needed
              if (TextUtils.isEmpty(format.toString())) {
                // Recheck unchecked format
                format.add((FileFormats.Format) flag);
                buttonView.setChecked(true);
                Toast.makeText(
                        getApplicationContext(),
                        getResources().getString(org.runnerup.common.R.string.File_need_one_format),
                        Toast.LENGTH_SHORT)
                    .show();
              }
            }
            tmp.put(DB.ACCOUNT.FORMAT, format.toString());
          } else {
            switch ((int) flag) {
              case DB.ACCOUNT.FLAG_UPLOAD:
              case DB.ACCOUNT.FLAG_LIVE:
                flags = Bitfield.set(flags, (Integer) flag, isChecked);
                break;
            }
            tmp.put(DB.ACCOUNT.FLAGS, flags);
          }
          String[] args = {mSynchronizerName};
          mDB.update(DB.ACCOUNT.TABLE, tmp, "name = ?", args);
        }
      };

  private final OnClickListener okButtonClick =
      v -> {
        if (mRunnerUpLiveApiAddress != null) {
          final SharedPreferences prefs =
              PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
          final Resources res = getResources();

          prefs
              .edit()
              .putString(
                  res.getString(R.string.pref_runneruplive_serveradress),
                  mRunnerUpLiveApiAddress.getText().toString())
              .apply();
          mRunnerUpLiveApiAddress = null;
        }
        if (mGitHubAuthConfig != null) {
          try {
            mGitHubAuthConfig.put("repo", mGitHubRepo.getText().toString().trim());
            mGitHubAuthConfig.put("directory", mGitHubDirectory.getText().toString().trim());
            mGitHubAuthConfig.put("token", mGitHubToken.getText().toString().trim());
            mGitHubAuthConfig.put("new_branch", mGitHubNewBranch.isChecked());
            mGitHubAuthConfig.put("branch_prefix", mGitHubBranchPrefix.getText().toString().trim());
          } catch (JSONException e) {
            e.printStackTrace();
          }
          ContentValues tmp = new ContentValues();
          tmp.put(DB.ACCOUNT.AUTH_CONFIG, mGitHubAuthConfig.toString());
          String[] args = {mSynchronizerName};
          mDB.update(DB.ACCOUNT.TABLE, tmp, "name = ?", args);

          Synchronizer synchronizer = syncManager.getSynchronizerByName(mSynchronizerName);
          if (synchronizer != null) {
            ContentValues config = new ContentValues();
            config.put("_id", synchronizer.getId());
            config.put(DB.ACCOUNT.AUTH_CONFIG, mGitHubAuthConfig.toString());
            synchronizer.init(config);
          }
          mGitHubAuthConfig = null;
        }
        finish();
      };

  private final OnClickListener disconnectButtonClick =
      new OnClickListener() {
        public void onClick(View v) {
          final CharSequence[] items = {
            getString(org.runnerup.common.R.string.Clear_uploads_from_phone)
          };
          final boolean[] selected = {true};
          new AlertDialog.Builder(AccountActivity.this)
              .setTitle(org.runnerup.common.R.string.Disconnect_account)
              .setPositiveButton(
                  org.runnerup.common.R.string.OK,
                  (dialog, which) ->
                      syncManager.disableSynchronizer(
                          disconnectCallback, mSynchronizerName, selected[0]))
              .setNegativeButton(
                  org.runnerup.common.R.string.Cancel,
                  // Do nothing but close the dialog
                  (dialog, which) -> dialog.dismiss())
              .setMultiChoiceItems(items, selected, (arg0, arg1, arg2) -> selected[arg1] = arg2)
              .show();
        }
      };

  private final SyncManager.Callback callback = (synchronizerName, status) -> {};

  private final SyncManager.Callback disconnectCallback = (synchronizerName, status) -> finish();
}
