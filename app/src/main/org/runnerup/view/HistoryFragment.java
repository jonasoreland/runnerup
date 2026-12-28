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

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.loader.app.LoaderManager;
import androidx.loader.app.LoaderManager.LoaderCallbacks;
import androidx.loader.content.Loader;
import org.runnerup.common.util.Constants;
import org.runnerup.db.ActivityCleaner;
import org.runnerup.db.DBHelper;
import org.runnerup.util.Formatter;
import org.runnerup.util.SimpleCursorLoader;

public class HistoryFragment extends Fragment implements Constants, LoaderCallbacks<Cursor> {

  private SQLiteDatabase mDB = null;
  private HistoryViewModel viewModel = null;

  private final ActivityResultLauncher<Intent> manualActivityLauncher =
      registerForActivityResult(
          new StartActivityForResult(),
          result -> LoaderManager.getInstance(this).restartLoader(0, null, this));

  private final ActivityResultLauncher<Intent> detailActivityLauncher =
      registerForActivityResult(
          new StartActivityForResult(),
          result -> LoaderManager.getInstance(this).restartLoader(0, null, this));

  private final HistoryScreenActions screenActions =
      new HistoryScreenActions() {
        @Override
        public void onActivityClick(long id) {
          Intent intent = new Intent(requireContext(), DetailActivity.class);
          intent.putExtra("ID", id);
          intent.putExtra("mode", "details");
          detailActivityLauncher.launch(intent);
        }

        @Override
        public void onAddClick() {
          manualActivityLauncher.launch(new Intent(requireContext(), ManualActivity.class));
        }
      };

  @NonNull
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    Context context = requireContext();
    Formatter formatter = new Formatter(context);
    viewModel = new ViewModelProvider(this).get(HistoryViewModel.class);
    return new HistoryComposeHost(context, viewModel.getUiState(), formatter, screenActions)
        .getComposeView();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    mDB = DBHelper.getReadableDatabase(requireContext());

    LoaderManager.getInstance(this).initLoader(0, null, this);

    new ActivityCleaner().conditionalRecompute(mDB);
  }

  @Override
  public void onResume() {
    super.onResume();
    LoaderManager.getInstance(this).restartLoader(0, null, this);
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    DBHelper.closeDB(mDB);
  }

  @NonNull
  @Override
  public Loader<Cursor> onCreateLoader(int arg0, Bundle arg1) {
    String[] from =
        new String[] {
          "_id", DB.ACTIVITY.START_TIME, DB.ACTIVITY.DISTANCE, DB.ACTIVITY.TIME, DB.ACTIVITY.SPORT
        };

    return new SimpleCursorLoader(
        requireContext(),
        mDB,
        DB.ACTIVITY.TABLE,
        from,
        "deleted == 0",
        null,
        DB.ACTIVITY.START_TIME + " desc");
  }

  @Override
  public void onLoadFinished(@NonNull Loader<Cursor> arg0, Cursor arg1) {
    viewModel.setActivities(arg1);
  }

  @Override
  public void onLoaderReset(@NonNull Loader<Cursor> arg0) {
    viewModel.setActivities(null);
  }
}
