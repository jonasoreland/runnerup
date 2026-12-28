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

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.DialogPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.TwoStatePreference
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What a [Preference] shows. */
@Immutable
data class PreferenceRow(
    val title: String,
    val summary: String,
    val category: Boolean,
    /** Null if the preference has no check box. */
    val checked: Boolean?,
    val enabled: Boolean,
    val selectable: Boolean,
)

/**
 * A preference screen that is drawn by Compose.
 *
 * The preferences still come from the XML file. The preference library stores the values, handles
 * the dependencies and shows the dialogs. Only its list view is replaced.
 */
abstract class ComposePreferenceFragment : PreferenceFragmentCompat() {
    private val _rows = MutableStateFlow(emptyList<PreferenceRow>())
    protected val rows: StateFlow<List<PreferenceRow>> = _rows.asStateFlow()

    private var preferences = emptyList<Preference>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        // The library needs its list, whose adapter tells when a preference has changed
        super.onCreateView(inflater, container, savedInstanceState)
        return createComposeView()
    }

    /** Creates the view of the screen, which shows [rows]. */
    protected open fun createComposeView(): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val preferenceRows by rows.collectAsState()
            RunnerUpTheme {
                PreferenceList(
                    rows = preferenceRows,
                    onClick = ::onRowClick,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView.adapter?.registerAdapterDataObserver(
            object : RecyclerView.AdapterDataObserver() {
                override fun onChanged() = updateRows()

                override fun onItemRangeChanged(positionStart: Int, itemCount: Int) = updateRows()

                override fun onItemRangeInserted(positionStart: Int, itemCount: Int) = updateRows()

                override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) = updateRows()

                override fun onItemRangeMoved(from: Int, to: Int, itemCount: Int) = updateRows()
            },
        )
        updateRows()
    }

    private fun updateRows() {
        // Null if the fragment has no preferences to show
        val screen: PreferenceGroup? = preferenceScreen
        preferences = screen?.visiblePreferences().orEmpty()
        _rows.value = preferences.map {
            PreferenceRow(
                title = it.title?.toString().orEmpty(),
                summary = it.summary?.toString().orEmpty(),
                category = it is PreferenceCategory,
                checked = (it as? TwoStatePreference)?.isChecked,
                enabled = it.isEnabled,
                selectable = it.isSelectable && it !is PreferenceCategory,
            )
        }
    }

    /** Does the same as a click on the view of a preference. */
    protected fun onRowClick(index: Int) {
        val preference = preferences.getOrNull(index) ?: return
        if (!preference.isEnabled || !preference.isSelectable) {
            return
        }
        when (preference) {
            is TwoStatePreference -> {
                val checked = !preference.isChecked
                if (preference.callChangeListener(checked)) {
                    preference.isChecked = checked
                }
            }

            is DialogPreference -> onDisplayPreferenceDialog(preference)
        }
        if (preference.onPreferenceClickListener?.onPreferenceClick(preference) == true) {
            return
        }
        if (!onPreferenceTreeClick(preference)) {
            preference.intent?.let { startActivity(it) }
        }
    }
}

private fun PreferenceGroup.visiblePreferences(): List<Preference> =
    (0 until preferenceCount).map { getPreference(it) }.filter { it.isVisible }.flatMap {
        if (it is PreferenceGroup) listOf(it) + it.visiblePreferences() else listOf(it)
    }

@Composable
internal fun PreferenceList(
    rows: List<PreferenceRow>,
    onClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    LazyColumn(modifier = modifier, contentPadding = contentPadding) {
        itemsIndexed(rows) { index, row ->
            if (row.category) {
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                CategoryRow(row)
            } else {
                PreferenceItem(row, onClick = { onClick(index) })
            }
        }
    }
}

@Composable
private fun CategoryRow(row: PreferenceRow) {
    Text(
        text = row.title,
        color = MaterialTheme.colorScheme.secondary,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun PreferenceItem(row: PreferenceRow, onClick: () -> Unit) {
    val clickable = row.enabled && row.selectable
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (row.checked != null) {
                    Modifier.toggleable(
                        value = row.checked,
                        enabled = clickable,
                        role = Role.Checkbox,
                        onValueChange = { onClick() },
                    )
                } else {
                    Modifier.clickable(enabled = clickable, onClick = onClick)
                },
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp)
            .alpha(if (row.enabled) 1f else 0.3f),
    ) {
        // Some rows are only an explanation
        if (row.title.isNotEmpty() || row.summary.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 16.dp),
            ) {
                if (row.title.isNotEmpty()) {
                    Text(
                        text = row.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                    )
                }
                if (row.summary.isNotEmpty()) {
                    Text(
                        text = row.summary,
                        // A disabled row is dimmed as a whole
                        color = if (row.enabled) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 10,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (row.checked != null) {
            // The row handles the click
            Checkbox(
                checked = row.checked,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkmarkColor = MaterialTheme.colorScheme.background,
                ),
                modifier = Modifier.padding(start = 22.dp, end = 6.dp),
            )
        }
    }
}
