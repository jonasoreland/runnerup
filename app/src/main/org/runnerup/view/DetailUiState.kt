package org.runnerup.view

import androidx.compose.runtime.Immutable

enum class DetailTab {
    NOTES, LAPS, MAP, GRAPH, UPLOAD
}

@Immutable
data class LapItemUiState(
    val id: Long,
    val typeLabel: String,
    val timeText: String,
    val distanceText: String,
    val paceText: String,
    val hrText: String,
    val hrVisible: Boolean,
    val hrInPlaceholder: Boolean
)

@Immutable
data class ReportAccountUiState(
    val id: Long,
    val name: String,
    val alreadySynched: Boolean,
    val selected: Boolean,
    val hasExternalLink: Boolean,
    val externalUrl: String?
)

@Immutable
data class DetailUiState(
    val mode: Int = 1, // 0 == MODE_SAVE, 1 == MODE_DETAILS
    val edit: Boolean = false,
    val uploading: Boolean = false,
    val distanceText: String = "",
    val timeText: String = "",
    val paceText: String = "",
    val showPaceSeparator: Boolean = true,
    val sportName: String = "",
    val manualDistanceText: String = "",
    val notesText: String = "",
    val showManualDistance: Boolean = true,
    val showHrZonesBar: Boolean = false,
    val mapTabVisible: Boolean = true,
    val selectedTab: DetailTab = DetailTab.NOTES,
    val laps: List<LapItemUiState> = emptyList(),
    val reports: List<ReportAccountUiState> = emptyList(),
    val hrZonesSummaryText: String = ""
)

interface DetailScreenActions {
    fun onBack()
    fun onShare()
    fun onEdit()
    fun onRecompute()
    fun onSimplify()
    fun onDelete()
    fun onTabSelected(tab: DetailTab)
    fun onSportClick()
    fun onManualDistanceChanged(value: String)
    fun onNotesChanged(value: String)
    fun onLapClick(lapId: Long) {}
    fun onAccountClick(accountId: Long) {}
    fun onAccountCheckedChange(accountId: Long, checked: Boolean) {}
    fun onAccountLongClick(accountId: Long) {}
    fun onConfigureAccounts() {}
    fun onResumeClick() {}
    fun onUploadClick() {}
    fun onSaveClick() {}
    fun onDiscardClick() {}
}
