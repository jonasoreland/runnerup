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
import android.os.Bundle;
import android.view.Window;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.fragment.app.FragmentContainerView;
import org.runnerup.R;

public class AudioCueSettingsActivity extends AppCompatActivity {
  public static final String SUFFIX = "_audio_cues";

  public void onCreate(Bundle savedInstanceState) {
    EdgeToEdge.enable(this);
    Window window = getWindow();
    WindowCompat.getInsetsController(window, window.getDecorView())
        .setAppearanceLightStatusBars(false);
    super.onCreate(savedInstanceState);

    FragmentContainerView container = new FragmentContainerView(this);
    container.setId(R.id.settings_fragment_container);
    setContentView(container);

    Intent intent = getIntent();
    String settingsName = intent.getStringExtra("name");

    // Ensure that the fragment is added only once
    if (savedInstanceState == null) {
      Bundle bundle = new Bundle();
      if (settingsName != null) {
        // If the Intent that started this Activity has an audio cue name, pass it to the Fragment.
        bundle.putString("name", settingsName);
      }

      getSupportFragmentManager()
          .beginTransaction()
          .setReorderingAllowed(true)
          .replace(R.id.settings_fragment_container, AudioCueSettingsFragment.class, bundle)
          .commit();
    }
  }
}
