/*
 * Copyright (C) 2026 RunnerUp contributors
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

package org.runnerup.view

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.viewpager2.widget.ViewPager2
import org.runnerup.R
import org.runnerup.common.R as CommonR

/** Icon and description of each page, in the order of [BottomNavFragmentStateAdapter]. */
private val tabs = listOf(
    R.drawable.ic_tab_main_24dp to CommonR.string.Start,
    R.drawable.ic_tab_history_24dp to CommonR.string.History,
    R.drawable.ic_tab_settings_24dp to CommonR.string.Settings,
)

/**
 * Hosts the pages and the bottom navigation in an activity.
 *
 * The pager is an Android view, as the pages are fragments. It also owns the selected page.
 */
class MainComposeHost(context: Context, private val pager: ViewPager2) {
    private var selectedPage by mutableIntStateOf(pager.currentItem)

    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            RunnerUpTheme {
                MainScreen(
                    pager = pager,
                    selectedPage = selectedPage,
                    onPageSelected = { pager.currentItem = it },
                )
            }
        }
    }

    init {
        pager.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                private var scrollState = ViewPager2.SCROLL_STATE_IDLE
                private var previousScrollState = ViewPager2.SCROLL_STATE_IDLE

                override fun onPageScrollStateChanged(state: Int) {
                    previousScrollState = scrollState
                    scrollState = state
                }

                override fun onPageScrolled(position: Int, offset: Float, offsetPixels: Int) {
                    // The icon follows a swipe, but not the animation after a tap on a tab
                    val swiping = scrollState == ViewPager2.SCROLL_STATE_DRAGGING ||
                        previousScrollState == ViewPager2.SCROLL_STATE_DRAGGING
                    if (swiping) {
                        selectedPage = if (offset < 0.5f) position else position + 1
                    }
                }

                override fun onPageSelected(position: Int) {
                    selectedPage = position
                }
            },
        )
    }
}

@Composable
fun MainScreen(pager: ViewPager2, selectedPage: Int, onPageSelected: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        AndroidView(
            factory = { pager },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        Surface {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .selectableGroup(),
            ) {
                tabs.forEachIndexed { index, (icon, label) ->
                    val selected = index == selectedPage
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = selected,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onPageSelected(index) },
                            ),
                    ) {
                        Icon(
                            painter = painterResource(icon),
                            contentDescription = stringResource(label),
                            tint = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
}
