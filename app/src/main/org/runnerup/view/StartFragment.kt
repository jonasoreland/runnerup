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

package org.runnerup.view

import android.Manifest
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.preference.PreferenceManager
import java.util.Locale
import org.runnerup.BuildConfig
import org.runnerup.R
import org.runnerup.common.R as CommonR
import org.runnerup.common.tracker.TrackerState
import org.runnerup.common.util.Constants
import org.runnerup.common.util.Constants.DB
import org.runnerup.common.util.ValueModel
import org.runnerup.db.DBHelper
import org.runnerup.hr.HRProvider
import org.runnerup.hr.MockHRProvider
import org.runnerup.notification.GpsBoundState
import org.runnerup.notification.GpsSearchingState
import org.runnerup.notification.NotificationManagerDisplayStrategy
import org.runnerup.notification.NotificationStateManager
import org.runnerup.tracker.GpsInformation
import org.runnerup.tracker.GpsStatus
import org.runnerup.tracker.Tracker
import org.runnerup.tracker.component.TrackerCadence
import org.runnerup.tracker.component.TrackerHRM
import org.runnerup.tracker.component.TrackerWear
import org.runnerup.util.Formatter
import org.runnerup.util.SafeParse
import org.runnerup.util.TickListener
import org.runnerup.workout.Dimension
import org.runnerup.workout.Sport
import org.runnerup.workout.Workout
import org.runnerup.workout.WorkoutBuilder
import org.runnerup.workout.WorkoutSerializer

class StartFragment : Fragment(), TickListener, GpsInformation {

    companion object {
        private const val TAB_BASIC = "basic"
        private const val TAB_INTERVAL = "interval"
        const val TAB_ADVANCED = "advanced"
        private const val STATE_SELECTED_TAB_POSITION = "selectedTab"
        private const val REQUEST_LOCATION = 3000
    }

    private enum class GpsLevel {
        NOT_FIXED,
        POOR,
        ACCEPTABLE,
        GOOD,
    }

    private val viewModel: StartViewModel by viewModels()

    private var statusDetailsShown = false
    private var runActivityPending = false
    private var mTracker: Tracker? = null
    private var mGpsStatus: GpsStatus? = null
    private var mWearNotifier: TrackerWear.WearNotifier? = null
    private var sportWithoutGps = false
    private var batteryLevelMessageShown = false

    private var simpleAudioListAdapter: AudioSchemeListAdapter? = null
    private var intervalAudioListAdapter: AudioSchemeListAdapter? = null
    private var advancedAudioListAdapter: AudioSchemeListAdapter? = null
    private var advancedWorkoutListAdapter: WorkoutListAdapter? = null
    private var hrZonesAdapter: HRZonesListAdapter? = null
    private var advancedWorkout: Workout? = null

    private var mDB: SQLiteDatabase? = null
    private var formatter: Formatter? = null
    private var notificationStateManager: NotificationStateManager? = null
    private var gpsSearchingState: GpsSearchingState? = null
    private var gpsBoundState: GpsBoundState? = null
    private var mIsBound = false
    private var selectedTabIndex = 0
    private var stepsVersion = 0

    private val runActivityLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        handleActivityResult(result.data)
    }

    private val prefChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, key ->
        if (key != null && isAdded && key == getString(R.string.pref_advanced_workout)) {
            val newName = sharedPrefs.getString(key, "") ?: ""
            if (newName.isNotEmpty()) {
                loadAdvanced(newName)
                reloadAdaptersIntoState()
            }
        }
    }

    private val startEventBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            activity?.runOnUiThread {
                val tracker = mTracker ?: return@runOnUiThread
                if (!viewModel.uiState.value.startButtonVisible) {
                    return@runOnUiThread
                }
                if (tracker.state == TrackerState.INIT ||
                    tracker.state == TrackerState.INITIALIZED ||
                    tracker.state == TrackerState.CONNECTED
                ) {
                    onStartButtonClick()
                }
            }
        }
    }

    private val trackerStateListener = ValueModel.ChangeListener<TrackerState> { _, _, _ ->
        onTick()
    }

    private val mConnection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            mTracker = (service as Tracker.LocalBinder).service
            onGpsTrackerBound()
            mTracker?.registerTrackerStateListener(trackerStateListener)
        }

        override fun onServiceDisconnected(className: ComponentName) {
            mTracker?.unregisterTrackerStateListener(trackerStateListener)
            mTracker = null
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by viewModel.uiState.collectAsState()
                RunnerUpTheme {
                    StartScreen(
                        state = state,
                        actions = StartScreenActions(
                            onTabSelected = ::selectTab,
                            onSportSelected = ::selectSport,
                            onBasicAudioSelected = { value ->
                                handleAudioSelection(R.string.pref_basic_audio, simpleAudioListAdapter, value)
                            },
                            onBasicTargetTypeSelected = ::selectBasicTargetType,
                            onBasicTargetPaceChanged = { value ->
                                if (WorkoutBuilder.validateSeconds(value)) {
                                    prefs().edit { putString(getString(R.string.pref_basic_target_pace_max), value) }
                                    viewModel.update { it.copy(basicTargetPace = value) }
                                }
                            },
                            onBasicTargetHrzSelected = { index ->
                                prefs().edit { putInt(getString(R.string.pref_basic_target_hrz), index) }
                                viewModel.update { it.copy(basicTargetHrzIndex = index) }
                            },
                            onIntervalAudioSelected = { value ->
                                handleAudioSelection(R.string.pref_interval_audio, intervalAudioListAdapter, value)
                            },
                            onIntervalRepetitionsChanged = { value ->
                                prefs().edit { putString(getString(R.string.pref_interval_repetitions), value) }
                                viewModel.update { it.copy(intervalRepetitions = value) }
                            },
                            onIntervalTypeSelected = { value ->
                                prefs().edit { putInt(getString(R.string.pref_interval_type), value) }
                                viewModel.update { it.copy(intervalType = value) }
                            },
                            onIntervalTimeChanged = { value ->
                                if (WorkoutBuilder.validateSeconds(value)) {
                                    prefs().edit { putString(getString(R.string.pref_interval_time), value) }
                                    viewModel.update { it.copy(intervalTime = value) }
                                }
                            },
                            onIntervalDistanceChanged = { value ->
                                prefs().edit { putString(getString(R.string.pref_interval_distance), value) }
                                viewModel.update {
                                    it.copy(
                                        intervalDistance = value,
                                        intervalDistanceDisplay = formatDistanceMeters(value),
                                    )
                                }
                            },
                            onIntervalRestTypeSelected = { value ->
                                prefs().edit { putInt(getString(R.string.pref_interval_rest_type), value) }
                                viewModel.update { it.copy(intervalRestType = value) }
                            },
                            onIntervalRestTimeChanged = { value ->
                                if (WorkoutBuilder.validateSeconds(value)) {
                                    prefs().edit { putString(getString(R.string.pref_interval_rest_time), value) }
                                    viewModel.update { it.copy(intervalRestTime = value) }
                                }
                            },
                            onIntervalRestDistanceChanged = { value ->
                                prefs().edit { putString(getString(R.string.pref_interval_rest_distance), value) }
                                viewModel.update {
                                    it.copy(
                                        intervalRestDistance = value,
                                        intervalRestDistanceDisplay = formatDistanceMeters(value),
                                    )
                                }
                            },
                            onAdvancedAudioSelected = { value ->
                                handleAudioSelection(R.string.pref_advanced_audio, advancedAudioListAdapter, value)
                            },
                            onAdvancedWorkoutSelected = ::handleAdvancedWorkoutSelection,
                            onAdvancedWorkoutChanged = { onWorkoutChanged() },
                            onToggleStatusDetails = ::toggleStatusDetails,
                            onGpsEnableClick = ::onGpsEnableClick,
                            onStartWorkout = ::onStartButtonClick,
                        ),
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        AppCompatDelegate.setCompatVectorFromResourcesEnabled(true)

        val context = requireContext()
        mDB = DBHelper.getWritableDatabase(context)
        formatter = Formatter(context)

        bindGpsTracker()
        mGpsStatus = GpsStatus(context)
        val notificationManager = ContextCompat.getSystemService(context, NotificationManager::class.java)
        //notificationStateManager = NotificationStateManager(NotificationManagerDisplayStrategy(notificationManager))
        gpsSearchingState = GpsSearchingState(context, this)
        gpsBoundState = GpsBoundState(context)

        val inflater = layoutInflater
        simpleAudioListAdapter = AudioSchemeListAdapter(mDB, inflater, false)
        intervalAudioListAdapter = AudioSchemeListAdapter(mDB, inflater, false)
        advancedAudioListAdapter = AudioSchemeListAdapter(mDB, inflater, false)
        advancedWorkoutListAdapter = WorkoutListAdapter(inflater)
        hrZonesAdapter = HRZonesListAdapter(context, inflater)

        val sports = Sport.getStringArray(resources).toList()
        val selectedSport = prefs().getInt(getString(R.string.pref_sport), DB.ACTIVITY.SPORT_RUNNING)
        sportWithoutGps = Sport.isWithoutGps(selectedSport)

        val targetLabels = resources.getStringArray(CommonR.array.target_types).toList()
        val targetValues = resources.getIntArray(R.array.target_values).toList()
        val intervalTypeLabels = resources.getStringArray(CommonR.array.types).toList()

        selectedTabIndex = savedInstanceState?.getInt(STATE_SELECTED_TAB_POSITION, 0) ?: 0
        val launchIntent = activity?.intent
        if (launchIntent != null && launchIntent.hasExtra("mode")) {
            if (launchIntent.getStringExtra("mode") == TAB_ADVANCED) {
                selectedTabIndex = 2
                launchIntent.removeExtra("mode")
            }
        }

        val p = prefs()
        val intervalDist = p.getString(getString(R.string.pref_interval_distance), "1000") ?: "1000"
        val restDist = p.getString(getString(R.string.pref_interval_rest_distance), "200") ?: "200"
        viewModel.update {
            it.copy(
                selectedTab = selectedTabIndex,
                sports = sports,
                selectedSportIndex = selectedSport.coerceIn(0, (sports.size - 1).coerceAtLeast(0)),
                targetTypeLabels = targetLabels,
                targetTypeValues = targetValues,
                basicTargetType = p.getInt(getString(R.string.pref_basic_target_type), -1),
                basicTargetPace = p.getString(getString(R.string.pref_basic_target_pace_max), "00:05:00") ?: "00:05:00",
                basicTargetHrzIndex = p.getInt(getString(R.string.pref_basic_target_hrz), 0),
                intervalRepetitions = p.getString(getString(R.string.pref_interval_repetitions), "8") ?: "8",
                intervalTypeLabels = intervalTypeLabels,
                intervalType = p.getInt(getString(R.string.pref_interval_type), 1),
                intervalTime = p.getString(getString(R.string.pref_interval_time), "00:01:00") ?: "00:01:00",
                intervalDistance = intervalDist,
                intervalDistanceDisplay = formatDistanceMeters(intervalDist),
                intervalRestType = p.getInt(getString(R.string.pref_interval_rest_type), 0),
                intervalRestTime = p.getString(getString(R.string.pref_interval_rest_time), "00:01:00") ?: "00:01:00",
                intervalRestDistance = restDist,
                intervalRestDistanceDisplay = formatDistanceMeters(restDist),
            )
        }
        reloadAdaptersIntoState()
        if (selectedTabIndex == 2) {
            loadAdvanced(null)
        }

        mWearNotifier = TrackerWear.WearNotifier(requireActivity().applicationContext).also {
            it.onViewCreated()
        }
    }

    override fun onStart() {
        super.onStart()
        registerStartEventListener()
    }

    override fun onResume() {
        super.onResume()
        reloadAdaptersIntoState()
        if (getSelectedTabTag() == TAB_ADVANCED) {
            loadAdvanced(null)
        }
        if (!mIsBound || mTracker == null) {
            bindGpsTracker()
        } else {
            onGpsTrackerBound()
        }
        updateView()
        prefs().registerOnSharedPreferenceChangeListener(prefChangeListener)
        mWearNotifier?.onResume()
    }

    override fun onPause() {
        super.onPause()
        prefs().unregisterOnSharedPreferenceChangeListener(prefChangeListener)
        if (getAutoStartGps()) {
            stopGps()
        } else {
            val tracker = mTracker
            if (tracker != null && (tracker.state == TrackerState.INITIALIZED || tracker.state == TrackerState.INITIALIZING)) {
                Log.i(javaClass.name, "mTracker.reset()")
                tracker.reset()
            }
        }
        mWearNotifier?.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_SELECTED_TAB_POSITION, selectedTabIndex)
    }

    override fun onStop() {
        super.onStop()
        unregisterStartEventListener()
    }

    override fun onDestroy() {
        stopGps()
        unbindGpsTracker()
        mGpsStatus = null
        DBHelper.closeDB(mDB)
        mDB = null
        super.onDestroy()
        mWearNotifier?.onDestroy()
    }

    private fun prefs(): SharedPreferences = PreferenceManager.getDefaultSharedPreferences(requireContext())

    private fun reloadAdaptersIntoState() {
        val simpleAudio = simpleAudioListAdapter ?: return
        val intervalAudio = intervalAudioListAdapter ?: return
        val advancedAudio = advancedAudioListAdapter ?: return
        val workoutAdapter = advancedWorkoutListAdapter ?: return
        val hrz = hrZonesAdapter ?: return

        simpleAudio.reload()
        intervalAudio.reload()
        advancedAudio.reload()
        workoutAdapter.reload()
        hrz.reload()

        val simpleAudioItems = (0 until simpleAudio.count).map { simpleAudio.getItem(it).toString() }
        val intervalAudioItems = (0 until intervalAudio.count).map { intervalAudio.getItem(it).toString() }
        val advancedAudioItems = (0 until advancedAudio.count).map { advancedAudio.getItem(it).toString() }
        val workoutItems = (0 until workoutAdapter.count).map { workoutAdapter.getItem(it).toString() }
        val hrZoneItems = (0 until hrz.count).mapNotNull { hrz.getItem(it)?.toString() }

        val p = prefs()
        val defaultLabel = getString(CommonR.string.Default)
        val basicAudioVal = p.getString(getString(R.string.pref_basic_audio), defaultLabel) ?: defaultLabel
        val intervalAudioVal = p.getString(getString(R.string.pref_interval_audio), defaultLabel) ?: defaultLabel
        val advancedAudioVal = p.getString(getString(R.string.pref_advanced_audio), defaultLabel) ?: defaultLabel
        val workoutVal = p.getString(getString(R.string.pref_advanced_workout), "") ?: ""

        val hrzDisabled = !hrz.hrZones.isConfigured
        var targetType = p.getInt(getString(R.string.pref_basic_target_type), -1)
        if (hrzDisabled && targetType == DB.DIMENSION.HRZ) {
            targetType = -1
            p.edit { putInt(getString(R.string.pref_basic_target_type), -1) }
        }

        viewModel.update {
            it.copy(
                basicAudioSchemes = simpleAudioItems,
                basicAudioScheme = if (basicAudioVal in simpleAudioItems) basicAudioVal else simpleAudioItems.firstOrNull().orEmpty(),
                intervalAudioSchemes = intervalAudioItems,
                intervalAudioScheme = if (intervalAudioVal in intervalAudioItems) intervalAudioVal else intervalAudioItems.firstOrNull().orEmpty(),
                advancedAudioSchemes = advancedAudioItems,
                advancedAudioScheme = if (advancedAudioVal in advancedAudioItems) advancedAudioVal else advancedAudioItems.firstOrNull().orEmpty(),
                advancedWorkouts = workoutItems,
                advancedWorkoutName = if (workoutVal.isNotEmpty()) workoutVal else workoutItems.firstOrNull().orEmpty(),
                hrZones = hrZoneItems,
                hrzDisabled = hrzDisabled,
                basicTargetType = targetType,
            )
        }
    }

    private fun selectTab(position: Int) {
        selectedTabIndex = position
        viewModel.update { it.copy(selectedTab = position) }
        if (position == 2) {
            loadAdvanced(null)
        }
        updateView()
    }

    private fun selectSport(sportId: Int) {
        prefs().edit { putInt(getString(R.string.pref_sport), sportId) }
        viewModel.update { it.copy(selectedSportIndex = sportId) }
        setGpsNotRequired(Sport.isWithoutGps(sportId))
        updateView()
    }

    private fun selectBasicTargetType(value: Int) {
        prefs().edit { putInt(getString(R.string.pref_basic_target_type), value) }
        viewModel.update { it.copy(basicTargetType = value) }
    }

    private fun handleAudioSelection(prefKeyRes: Int, adapter: AudioSchemeListAdapter?, value: String) {
        val lastItem = adapter?.takeIf { it.count > 0 }?.getItem(adapter.count - 1)?.toString()
        if (value == lastItem) {
            startActivity(Intent(requireContext(), AudioCueSettingsActivity::class.java))
            return
        }
        prefs().edit { putString(getString(prefKeyRes), value) }
        viewModel.update { state ->
            when (prefKeyRes) {
                R.string.pref_basic_audio -> state.copy(basicAudioScheme = value)
                R.string.pref_interval_audio -> state.copy(intervalAudioScheme = value)
                else -> state.copy(advancedAudioScheme = value)
            }
        }
    }

    private fun handleAdvancedWorkoutSelection(value: String) {
        val adapter = advancedWorkoutListAdapter
        val lastItem = adapter?.takeIf { it.count > 0 }?.getItem(adapter.count - 1)?.toString()
        if (value == lastItem) {
            startActivity(Intent(requireContext(), ManageWorkoutsActivity::class.java))
            return
        }
        prefs().edit { putString(getString(R.string.pref_advanced_workout), value) }
        viewModel.update { it.copy(advancedWorkoutName = value) }
        loadAdvanced(value)
        updateView()
    }

    private fun formatDistanceMeters(value: String): String {
        return if (value.isEmpty()) {
            ""
        } else {
            String.format(
                Locale.getDefault(),
                "%s %s",
                value,
                getString(CommonR.string.metrics_distance_m),
            )
        }
    }

    private fun setGpsNotRequired(value: Boolean) {
        if (sportWithoutGps == value) {
            return
        }
        sportWithoutGps = value
        if (sportWithoutGps) {
            mTracker?.setWithoutGps(true)
        } else {
            Log.e(javaClass.name, "mTracker.reset()")
            mTracker?.let { tracker ->
                tracker.setWithoutGps(false)
                tracker.reset()
                if (mGpsStatus?.isStarted == true) {
                    tracker.setup()
                    startGps()
                }
            }
        }
    }

    private fun registerStartEventListener() {
        val intentFilter = IntentFilter().apply {
            addAction(Constants.Intents.START_ACTIVITY)
            addAction(Constants.Intents.START_WORKOUT)
        }
        ContextCompat.registerReceiver(
            requireActivity(),
            startEventBroadcastReceiver,
            intentFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    private fun unregisterStartEventListener() {
        try {
            requireActivity().unregisterReceiver(startEventBroadcastReceiver)
        } catch (_: Exception) {
        }
    }

    private fun onGpsTrackerBound() {
        val tracker = mTracker ?: return
        val missingEssentialPermission = checkPermissions(false)
        tracker.setWithoutGps(sportWithoutGps)
        if (!missingEssentialPermission && getAutoStartGps()) {
            startGps()
        } else {
            Log.d(javaClass.name, "onGpsTrackerBound state: ${tracker.state}")
            when (tracker.state) {
                TrackerState.INIT, TrackerState.CLEANUP -> tracker.setup()
                else -> {}
            }
        }
        updateView()
    }

    fun getAutoStartGps(): Boolean {
        val ctx = activity?.applicationContext ?: return false
        val pref = PreferenceManager.getDefaultSharedPreferences(ctx)
        return pref.getBoolean(getString(R.string.pref_startgps), false)
    }

    private fun startGps() {
        Log.d(javaClass.name, "StartFragment.startGps()")
        val gpsStatus = mGpsStatus
        if (!sportWithoutGps) {
            if (gpsStatus != null && !gpsStatus.isEnabled) {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            gpsSearchingState?.let { notificationStateManager?.displayNotificationState(it) }
        }
        if (gpsStatus != null && !gpsStatus.isStarted) {
            gpsStatus.start(this)
        }
        mTracker?.let { tracker ->
            tracker.setWithoutGps(sportWithoutGps)
            tracker.connect()
        }
    }

    fun stopGps() {
        Log.d(javaClass.name, "StartFragment.stopGps() skipStop: $runActivityPending")
        if (runActivityPending) {
            return
        }
        mGpsStatus?.stop(this)
        mTracker?.reset()
        notificationStateManager?.cancelNotification()
    }

    fun isGpsLogging(): Boolean {
        return mGpsStatus?.isLogging == true
    }

    private fun notificationBatteryLevel(batteryLevel: Int) {
        if (batteryLevel < 0 || batteryLevel > 100) {
            return
        }
        val context = requireContext()
        val prefKey = getString(R.string.pref_battery_level_low_notification_discard)
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)

        val batteryLevelHighThreshold = SafeParse.parseInt(
            prefs.getString(getString(R.string.pref_battery_level_high_threshold), "75"),
            75,
        )
        if (batteryLevel > batteryLevelHighThreshold && prefs.contains(prefKey)) {
            prefs.edit { remove(prefKey) }
            return
        }

        val batteryLevelLowThreshold = SafeParse.parseInt(
            prefs.getString(getString(R.string.pref_battery_level_low_threshold), "15"),
            15,
        )
        if (batteryLevel > batteryLevelLowThreshold || prefs.getBoolean(prefKey, false)) {
            return
        }

        val dontShowAgain = CheckBox(context).apply {
            text = resources.getText(CommonR.string.Do_not_show_again)
        }

        AlertDialog.Builder(context)
            .setView(dontShowAgain)
            .setCancelable(false)
            .setTitle(CommonR.string.Warning)
            .setMessage(
                "${resources.getText(CommonR.string.Low_HRM_battery_level)}\n" +
                    "${resources.getText(CommonR.string.Battery_level)}: $batteryLevel%",
            )
            .setPositiveButton(CommonR.string.OK) { _, _ ->
                if (dontShowAgain.isChecked) {
                    prefs.edit { putBoolean(prefKey, true) }
                }
            }
            .show()
    }

    private fun getSelectedTabTag(): String = when (selectedTabIndex) {
        1 -> TAB_INTERVAL
        2 -> TAB_ADVANCED
        else -> TAB_BASIC
    }

    private fun prepareWorkout(): Workout? {
        val ctx = requireActivity().applicationContext
        val pref = PreferenceManager.getDefaultSharedPreferences(ctx)
        val audioPref: SharedPreferences?
        val w: Workout?
        when (getSelectedTabTag()) {
            TAB_BASIC -> {
                audioPref = WorkoutBuilder.getAudioCuePreferences(ctx, pref, getString(R.string.pref_basic_audio))
                val target = Dimension.valueOf(viewModel.uiState.value.basicTargetType)
                w = WorkoutBuilder.createDefaultWorkout(resources, pref, target)
            }
            TAB_INTERVAL -> {
                audioPref = WorkoutBuilder.getAudioCuePreferences(ctx, pref, getString(R.string.pref_interval_audio))
                w = WorkoutBuilder.createDefaultIntervalWorkout(resources, pref)
            }
            TAB_ADVANCED -> {
                audioPref = WorkoutBuilder.getAudioCuePreferences(ctx, pref, getString(R.string.pref_advanced_audio))
                w = advancedWorkout
            }
            else -> {
                audioPref = null
                w = null
            }
        }
        if (w != null) {
            WorkoutBuilder.prepareWorkout(resources, pref, w)
            WorkoutBuilder.addAudioCuesToWorkout(resources, w, audioPref, pref)
        }
        return w
    }

    private fun startWorkout() {
        mGpsStatus?.stop(this)
        unregisterStartEventListener()
        val tracker = mTracker ?: return
        tracker.workout = prepareWorkout()
        tracker.start()

        runActivityPending = true
        val intent = Intent(requireContext(), RunActivity::class.java)
        runActivityLauncher.launch(intent)
        notificationStateManager?.cancelNotification()
    }

    private fun onStartButtonClick() {
        if (mTracker?.state == TrackerState.CONNECTED) {
            startWorkout()
            return
        }
        updateView()
    }

    private fun onGpsEnableClick() {
        if (checkPermissions(true)) {
            return
        }
        if (mTracker?.state != TrackerState.CONNECTED) {
            startGps()
        }
        updateView()
    }

    private fun getPermissions(): List<String> {
        val requiredPerms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        val ctx = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            requiredPerms.add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            val enabled = prefs().getBoolean(getString(R.string.pref_use_cadence_step_sensor), true)
            if (enabled && TrackerCadence.isAvailable(ctx)) {
                requiredPerms.add(Manifest.permission.ACTIVITY_RECOGNITION)
            }
        }
        val packageManager = ctx.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) ||
                packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH))
        ) {
            val btDeviceName = prefs().getString(getString(R.string.pref_bt_name), null)
            if (!btDeviceName.isNullOrEmpty()) {
                requiredPerms.add(Manifest.permission.BLUETOOTH_CONNECT)
                requiredPerms.add(Manifest.permission.BLUETOOTH_SCAN)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requiredPerms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return requiredPerms
    }

    private fun checkPermissions(popup: Boolean): Boolean {
        var missingEssentialPermission = false
        var missingAnyPermission = false
        val requiredPerms = getPermissions()
        val requestPerms = mutableListOf<String>()
        val ctx = requireContext()

        for (perm in requiredPerms) {
            if (ContextCompat.checkSelfPermission(ctx, perm) != PackageManager.PERMISSION_GRANTED) {
                missingAnyPermission = true
                val nonEssential =
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && perm == Manifest.permission.ACTIVITY_RECOGNITION) ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            (perm == Manifest.permission.BLUETOOTH_CONNECT || perm == Manifest.permission.BLUETOOTH_SCAN)) ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && perm == Manifest.permission.POST_NOTIFICATIONS)
                missingEssentialPermission = missingEssentialPermission || !nonEssential
                if (ActivityCompat.shouldShowRequestPermissionRationale(requireActivity(), perm)) {
                    Log.i(javaClass.name, "Permission $perm is explicitly denied")
                } else {
                    requestPerms.add(perm)
                }
            }
        }

        if (missingAnyPermission && (popup && missingEssentialPermission || requestPerms.isNotEmpty())) {
            val baseMessage = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> getString(CommonR.string.GPS_permission_text_Android12)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> getString(CommonR.string.GPS_permission_text)
                else -> getString(CommonR.string.GPS_permission_text_pre_Android10)
            }
            val builder = AlertDialog.Builder(ctx)
                .setTitle(CommonR.string.GPS_permission_required)
                .setNegativeButton(CommonR.string.Cancel) { dialog, _ -> dialog.dismiss() }
            if (requestPerms.isNotEmpty()) {
                val permissions = requestPerms.toTypedArray()
                builder
                    .setPositiveButton(CommonR.string.OK) { _, _ ->
                        activity?.let { ActivityCompat.requestPermissions(it, permissions, REQUEST_LOCATION) }
                    }
                    .setMessage("$baseMessage\n${getString(CommonR.string.Request_permission_text)}")
            } else {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", ctx.packageName, null))
                builder
                    .setPositiveButton(CommonR.string.OK) { _, _ -> startActivity(intent) }
                    .setMessage("$baseMessage\n\n${getString(CommonR.string.Request_permission_text)}")
            }
            builder.show()
        }

        val p = prefs()
        val suppressOptimizeBatteryPopup = p.getBoolean(getString(R.string.pref_suppress_battery_optimization_popup), false)
        val pm = ContextCompat.getSystemService(ctx, PowerManager::class.java)
        if ((popup || getAutoStartGps()) &&
            !suppressOptimizeBatteryPopup &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            pm != null && !pm.isIgnoringBatteryOptimizations(ctx.packageName)
        ) {
            val intent: Intent
            val msgId: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", ctx.packageName, null))
                msgId = CommonR.string.Battery_optimization_check_text_Android9
            } else {
                intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                msgId = CommonR.string.Battery_optimization_check_text
            }
            AlertDialog.Builder(ctx)
                .setTitle(CommonR.string.Battery_optimization_check)
                .setMessage(msgId)
                .setPositiveButton(CommonR.string.OK) { _, _ -> startActivity(intent) }
                .setNeutralButton(CommonR.string.Do_not_show_again) { _, _ ->
                    p.edit { putBoolean(getString(R.string.pref_suppress_battery_optimization_popup), true) }
                }
                .setNegativeButton(CommonR.string.Cancel) { dialog, _ -> dialog.dismiss() }
                .show()
        }
        return missingEssentialPermission
    }

    private fun toggleStatusDetails() {
        statusDetailsShown = !statusDetailsShown
        updateView()
    }

    private fun getGpsLevel(gpsAccuracyMeters: Double, sats: Int): GpsLevel {
        if (mGpsStatus?.isFixed != true) {
            return GpsLevel.NOT_FIXED
        }
        return when {
            gpsAccuracyMeters <= 7 && sats > 7 -> GpsLevel.GOOD
            gpsAccuracyMeters <= 15 && sats > 4 -> GpsLevel.ACCEPTABLE
            else -> GpsLevel.POOR
        }
    }

    fun updateView() {
        if (!isAdded) {
            return
        }
        val gpsStatus = mGpsStatus
        val tracker = mTracker

        // GPS enable button
        val gpsEnableText = if (gpsStatus == null || gpsStatus.isStarted) {
            null
        } else if (sportWithoutGps) {
            getString(CommonR.string.Start_tracker)
        } else if (gpsStatus.isEnabled) {
            getString(CommonR.string.Start_GPS)
        } else {
            getString(CommonR.string.Enable_GPS)
        }

        // Start button visibility
        val startVisible =
            gpsStatus != null &&
                gpsStatus.isStarted &&
                (sportWithoutGps || (gpsStatus.isLogging && gpsStatus.isFixed)) &&
                tracker != null &&
                mIsBound &&
                tracker.state == TrackerState.CONNECTED &&
                !(getSelectedTabTag() == TAB_ADVANCED && advancedWorkout == null)

        // GPS status
        val gpsIconRes: Int?
        val gpsMsg: String
        val gpsDetailMsg: String
        if (gpsStatus == null || !gpsStatus.isEnabled || !gpsStatus.isStarted || sportWithoutGps) {
            val offMsg = getString(CommonR.string.GPS_indicator_off)
            gpsIconRes = null
            gpsMsg = offMsg
            gpsDetailMsg = offMsg
        } else {
            val satFixedCount = gpsStatus.satellitesFixed
            val satAvailCount = gpsStatus.satellitesAvailable
            val accuracy = getGpsAccuracy()
            val gpsAccuracy = getGpsAccuracyString(accuracy)
            gpsDetailMsg = if (gpsAccuracy.isEmpty()) {
                String.format(getString(CommonR.string.GPS_status_no_accuracy), satFixedCount, satAvailCount)
            } else {
                String.format(getString(CommonR.string.GPS_status_accuracy), satFixedCount, satAvailCount, gpsAccuracy)
            }
            when (getGpsLevel(accuracy.toDouble(), satFixedCount)) {
                GpsLevel.NOT_FIXED -> {
                    gpsIconRes = R.drawable.ic_gps_0
                    gpsMsg = getString(CommonR.string.Waiting_for_GPS)
                    gpsSearchingState?.let { notificationStateManager?.displayNotificationState(it) }
                }
                GpsLevel.POOR -> {
                    gpsIconRes = R.drawable.ic_gps_1
                    gpsMsg = getString(CommonR.string.GPS_level_poor)
                    gpsBoundState?.let { notificationStateManager?.displayNotificationState(it) }
                }
                GpsLevel.ACCEPTABLE -> {
                    gpsIconRes = R.drawable.ic_gps_2
                    gpsMsg = getString(CommonR.string.GPS_level_acceptable)
                    gpsBoundState?.let { notificationStateManager?.displayNotificationState(it) }
                }
                GpsLevel.GOOD -> {
                    gpsIconRes = R.drawable.ic_gps_3
                    gpsMsg = getString(CommonR.string.GPS_level_good)
                    gpsBoundState?.let { notificationStateManager?.displayNotificationState(it) }
                }
            }
        }

        // HR status
        val hrPresent = tracker != null && tracker.isComponentConfigured(TrackerHRM.NAME)
        val hrMsg = if (hrPresent) {
            if (tracker.isComponentConnected(TrackerHRM.NAME) && tracker.currentHRValue != null && !batteryLevelMessageShown) {
                batteryLevelMessageShown = true
                notificationBatteryLevel(tracker.currentBatteryLevel)
            }
            getHRDetailString()
        } else {
            ""
        }

        // Wear OS status
        val wearPresent = tracker != null && tracker.isComponentConfigured(TrackerWear.NAME)
        val wearMsg = if (wearPresent && !tracker.isComponentConnected(TrackerWear.NAME)) "?" else ""

        viewModel.update {
            it.copy(
                statusDetailsShown = statusDetailsShown,
                gpsEnableButtonText = gpsEnableText,
                startButtonVisible = startVisible,
                gpsIconRes = gpsIconRes,
                gpsMessage = gpsMsg,
                gpsDetailMessage = gpsDetailMsg,
                hrIndicatorVisible = hrPresent,
                hrMessage = hrMsg,
                wearOsIndicatorVisible = wearPresent,
                wearOsMessage = wearMsg,
                showNoDevicesConnected = !hrPresent && !wearPresent && statusDetailsShown,
            )
        }
    }

    override fun getGpsAccuracy(): Float {
        return mTracker?.lastKnownLocation?.accuracy ?: -1f
    }

    private fun getGpsAccuracyString(accuracy: Float): String {
        val fmt = formatter ?: return ""
        val tracker = mTracker ?: return ""
        var res = ""
        if (accuracy > 0) {
            val accString = fmt.formatElevation(Formatter.Format.TXT_LONG, accuracy.toDouble())
            val elevation = tracker.currentElevation
            res = if (elevation != null) {
                String.format(
                    Locale.getDefault(),
                    getString(CommonR.string.GPS_accuracy_elevation),
                    accString,
                    fmt.formatElevation(Formatter.Format.TXT_LONG, elevation),
                )
            } else {
                String.format(
                    Locale.getDefault(),
                    getString(CommonR.string.GPS_accuracy_no_elevation),
                    accString,
                )
            }
        }
        if (BuildConfig.DEBUG && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val l: Location? = tracker.lastKnownLocation
            if (l != null) {
                res += String.format(
                    Locale.getDefault(),
                    " [%1\$s, %2\$s/%3\$s, %4$.1f/%5$.1f deg]",
                    fmt.formatElevation(Formatter.Format.TXT_LONG, l.verticalAccuracyMeters.toDouble()),
                    fmt.formatSpeed(Formatter.Format.TXT_SHORT, l.speed.toDouble()),
                    fmt.formatSpeed(Formatter.Format.TXT_LONG, l.speedAccuracyMetersPerSecond.toDouble()),
                    l.bearing,
                    l.bearingAccuracyDegrees,
                )
            }
        }
        return res
    }

    private fun getHRDetailString(): String {
        val tracker = mTracker ?: return ""
        val str = StringBuilder()
        val p = prefs()
        val btDeviceName = p.getString(getString(R.string.pref_bt_name), null)
        if (btDeviceName != null) {
            str.append(btDeviceName)
        } else if (MockHRProvider.NAME == p.getString(getString(R.string.pref_bt_provider), "")) {
            str.append("mock: ").append(p.getString(getString(R.string.pref_bt_address), "???"))
        }
        if (tracker.isComponentConnected(TrackerHRM.NAME)) {
            val hrVal = tracker.currentHRValue
            if (hrVal != null) {
                str.append(" ").append(hrVal)
                val batteryLevel = tracker.currentBatteryLevel
                if (batteryLevel != HRProvider.BATTERY_LEVEL_UNAVAILABLE) {
                    str.append(" ").append(batteryLevel).append("%")
                }
            }
        }
        return str.toString()
    }

    private fun bindGpsTracker() {
        mIsBound = requireActivity().applicationContext.bindService(
            Intent(requireContext(), Tracker::class.java),
            mConnection,
            Context.BIND_AUTO_CREATE,
        )
    }

    private fun unbindGpsTracker() {
        if (mIsBound) {
            requireActivity().applicationContext.unbindService(mConnection)
            mIsBound = false
        }
        mTracker?.unregisterTrackerStateListener(trackerStateListener)
        mTracker = null
    }

    private fun handleActivityResult(data: Intent?) {
        registerStartEventListener()
        if (data != null) {
            data.getStringExtra("url")?.let { Log.d(javaClass.name, "data.getStringExtra(\"url\") => $it") }
            data.getStringExtra("ex")?.let { Log.d(javaClass.name, "data.getStringExtra(\"ex\") => $it") }
            data.getStringExtra("obj")?.let { Log.d(javaClass.name, "data.getStringExtra(\"obj\") => $it") }
        }
        runActivityPending = false
        if (!mIsBound || mTracker == null) {
            bindGpsTracker()
        } else {
            onGpsTrackerBound()
        }
        updateView()
    }

    override fun onTick() {
        updateView()
    }

    private fun loadAdvanced(name: String?) {
        val ctx = activity?.applicationContext ?: return
        val workoutName = name ?: PreferenceManager.getDefaultSharedPreferences(ctx)
            .getString(getString(R.string.pref_advanced_workout), "") ?: ""
        advancedWorkout = null
        if (workoutName.isEmpty()) {
            viewModel.update { it.copy(advancedSteps = emptyList(), advancedStepsVersion = ++stepsVersion) }
            return
        }
        try {
            val loaded = WorkoutSerializer.readFile(ctx, workoutName)
            advancedWorkout = loaded
            viewModel.update {
                it.copy(
                    advancedWorkoutName = workoutName,
                    advancedSteps = loaded.stepList,
                    advancedStepsVersion = ++stepsVersion,
                )
            }
        } catch (ex: Exception) {
            Log.e(javaClass.name, "Failed to load workout: $workoutName", ex)
            activity?.let { act ->
                AlertDialog.Builder(act)
                    .setTitle(getString(CommonR.string.Failed_to_load_workout))
                    .setMessage(ex.toString())
                    .setPositiveButton(CommonR.string.OK) { dialog, _ -> dialog.dismiss() }
                    .show()
            }
        }
    }

    override fun getSatellitesAvailable(): Int = mGpsStatus?.satellitesAvailable ?: 0

    override fun getSatellitesFixed(): Int = mGpsStatus?.satellitesFixed ?: 0

    private fun onWorkoutChanged() {
        val workout = advancedWorkout ?: return
        val name = viewModel.uiState.value.advancedWorkoutName
        val ctx = activity?.applicationContext ?: return
        try {
            WorkoutSerializer.writeFile(ctx, name, workout)
            viewModel.update {
                it.copy(
                    advancedSteps = workout.stepList,
                    advancedStepsVersion = ++stepsVersion,
                )
            }
        } catch (ex: Exception) {
            context?.let {
                AlertDialog.Builder(it)
                    .setTitle(CommonR.string.Failed_to_load_workout)
                    .setMessage(ex.toString())
                    .setPositiveButton(CommonR.string.OK) { dialog, _ -> dialog.dismiss() }
                    .show()
            }
        }
    }
}
