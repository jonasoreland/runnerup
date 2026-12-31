/*
 * Copyright (C) 2025 jonas.oreland@gmail.com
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

package org.runnerup.util;

import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class ViewUtil {

  public interface BottomPaddingProvider {
    int getBottomPadding(WindowInsetsCompat windowInsets, Insets sysBars, Insets ime);
  }

  /**
   * insets, keep margin for navigation
   *
   * @param rootView
   * @param marginLayout Adjust margins to avoid gesture conflicts
   */
  public static void Insets(View rootView, boolean marginLayout) {
    ViewCompat.setOnApplyWindowInsetsListener(
        rootView,
        new OnApplyWindowInsetsListener() {
          @NonNull
          @Override
          public WindowInsetsCompat onApplyWindowInsets(
              @NonNull View v, @NonNull WindowInsetsCompat windowInsets) {

            // Pad the root layout for navigation bar
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            int top = marginLayout ? 0 : systemBars.top;
            v.setPadding(systemBars.left, top, systemBars.right, systemBars.bottom);

            if (marginLayout) {
              // Adjust margins to avoid gesture conflicts
              ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
              mlp.topMargin = systemBars.top;
            }

            return WindowInsetsCompat.CONSUMED;
          }
        });
  }

  /**
   * insets to top (and sides), flow over navigation bar
   *
   * @param rootView
   */
  public static void Insets(View rootView) {
    ViewCompat.setOnApplyWindowInsetsListener(
        rootView,
        new OnApplyWindowInsetsListener() {
          @NonNull
          @Override
          public WindowInsetsCompat onApplyWindowInsets(
              @NonNull View v, @NonNull WindowInsetsCompat windowInsets) {

            // Pad the root layout, except bottom (no button)
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return WindowInsetsCompat.CONSUMED;
          }
        });
  }

  /**
   * Inserts adjusting for input (ime) possibly displayed
   *
   * @param rootView
   * @param paddingProvider
   * @param bottomPaddingView
   */
  public static void Insets(
      View rootView, BottomPaddingProvider paddingProvider, View bottomPaddingView) {
    ViewCompat.setOnApplyWindowInsetsListener(
        rootView,
        new OnApplyWindowInsetsListener() {
          @NonNull
          @Override
          public WindowInsetsCompat onApplyWindowInsets(
              @NonNull View v, @NonNull WindowInsetsCompat windowInsets) {

            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(systemBars.bottom, ime.bottom);

            int bottomPadding =
                paddingProvider != null
                    ? paddingProvider.getBottomPadding(windowInsets, systemBars, ime)
                    : bottomInset;

            v.setPadding(systemBars.left, 0, systemBars.right, bottomPadding);

            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp instanceof ViewGroup.MarginLayoutParams mlp) {
              if (mlp.topMargin != systemBars.top) {
                mlp.topMargin = systemBars.top;
                v.setLayoutParams(mlp);
              }
            }

            if (bottomPaddingView != null) {
              bottomPaddingView.setPadding(
                  bottomPaddingView.getPaddingLeft(),
                  bottomPaddingView.getPaddingTop(),
                  bottomPaddingView.getPaddingRight(),
                  Math.max(0, bottomInset - bottomPadding));
            }
            return windowInsets;
          }
        });
  }
}
