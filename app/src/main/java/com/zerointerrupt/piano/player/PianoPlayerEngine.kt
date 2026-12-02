package com.zerointerrupt.piano.player

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.zerointerrupt.piano.converter.ClickBundleExporter
import com.zerointerrupt.piano.converter.ExportBundleSummary
import com.zerointerrupt.piano.converter.ScoreConverter
import com.zerointerrupt.piano.model.CalibrationGrid
import com.zerointerrupt.piano.model.CalibrationProfile
import com.zerointerrupt.piano.model.KeyboardMode
import com.zerointerrupt.piano.model.PianoConfigStore
import com.zerointerrupt.piano.model.PianoNoteEvent
import com.zerointerrupt.piano.model.PianoScore
import com.zerointerrupt.piano.model.PianoSettings
import com.zerointerrupt.piano.model.TrashedCalibrationProfileEntry
import com.zerointerrupt.piano.model.TrashedScoreEntry
import com.zerointerrupt.piano.rpc.RpcClient
import com.zerointerrupt.piano.rpc.RpcConnectionProbe
import com.zerointerrupt.piano.rpc.RpcTapCmd
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToLong

enum class PlaybackStatus {
    IDLE,
    PLAYING,
    PAUSED,
    ERROR
}

enum class OverlayMode {
    OFF,
    PLAYER_BAR,
    CALIBRATION
}

data class PlaybackSnapshot(
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val eventIndex: Int = 0,
    val totalEvents: Int = 0,
    val activeKeys: Set<String> = emptySet(),
    val message: String = ""
)

data class DeletedScoreRecord(
    val score: PianoScore,
    val mode: KeyboardMode,
    val wasSelected: Boolean
)

data class DeletedCalibrationProfileRecord(
    val profile: CalibrationProfile,
    val index: Int,
    val wasActive: Boolean
)

object PianoPlayerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rpcClient = RpcClient()

    private lateinit var appContext: Context
    private var playJob: Job? = null

    private val _scores = MutableStateFlow<List<PianoScore>>(emptyList())
    val scores: StateFlow<List<PianoScore>> = _scores.asStateFlow()

    private val _selectedScore = MutableStateFlow<PianoScore?>(null)
    val selectedScore: StateFlow<PianoScore?> = _selectedScore.asStateFlow()

    private val _settings = MutableStateFlow(PianoSettings())
    val settings: StateFlow<PianoSettings> = _settings.asStateFlow()

    private val _calibration = MutableStateFlow(CalibrationGrid())
    val calibration: StateFlow<CalibrationGrid> = _calibration.asStateFlow()

    private val _calibrationProfiles = MutableStateFlow<List<CalibrationProfile>>(
        listOf(CalibrationProfile(CalibrationProfile.DEFAULT_PROFILE_ID, CalibrationProfile.DEFAULT_PROFILE_NAME))
    )
    val calibrationProfiles: StateFlow<List<CalibrationProfile>> = _calibrationProfiles.asStateFlow()

    private val _activeCalibrationProfileId = MutableStateFlow(CalibrationProfile.DEFAULT_PROFILE_ID)
    val activeCalibrationProfileId: StateFlow<String> = _activeCalibrationProfileId.asStateFlow()

    private val _trashedScores = MutableStateFlow<List<TrashedScoreEntry>>(emptyList())
    val trashedScores: StateFlow<List<TrashedScoreEntry>> = _trashedScores.asStateFlow()

    private val _trashedCalibrationProfiles = MutableStateFlow<List<TrashedCalibrationProfileEntry>>(emptyList())
    val trashedCalibrationProfiles: StateFlow<List<TrashedCalibrationProfileEntry>> =
        _trashedCalibrationProfiles.asStateFlow()

    fun currentCalibrationProfile(): CalibrationProfile {
        val id = _activeCalibrationProfileId.value
        val list = _calibrationProfiles.value
        return list.firstOrNull { it.id == id } ?: list.firstOrNull()
            ?: CalibrationProfile(CalibrationProfile.DEFAULT_PROFILE_ID, CalibrationProfile.DEFAULT_PROFILE_NAME, _settings.value.keyboardMode, _calibration.value)
    }

    private val _probeState = MutableStateFlow<RpcConnectionProbe?>(null)
    val probeState: StateFlow<RpcConnectionProbe?> = _probeState.asStateFlow()

    private val _overlayMode = MutableStateFlow(OverlayMode.OFF)
    val overlayMode: StateFlow<OverlayMode> = _overlayMode.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackSnapshot())
    val playback: StateFlow<PlaybackSnapshot> = _playback.asStateFlow()

    @Volatile
    private var liveSpeed: Float = 1.0f
    @Volatile
    private var seekRequestMs: Long? = null

    fun initialize(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        PianoConfigStore.ensureMidiDirectories(appContext)
        val loadedSettings = PianoConfigStore.loadSettings(appContext)
        val loadedProfiles = PianoConfigStore.loadCalibrationProfiles(appContext)
        val savedActiveId = PianoConfigStore.loadActiveCalibrationProfileId(appContext)
        val activeProfile = loadedProfiles.firstOrNull { it.id == savedActiveId } ?: loadedProfiles.first()
        val loadedScores = PianoConfigStore.loadAllScores(appContext, loadedSettings.keyboardMode)

        _settings.value = loadedSettings
        liveSpeed = loadedSettings.speedMultiplier
        _calibrationProfiles.value = loadedProfiles
        _activeCalibrationProfileId.value = activeProfile.id
        _calibration.value = activeProfile.grid.clamped()
        _scores.value = loadedScores
        _trashedScores.value = PianoConfigStore.loadTrashedScores(appContext)
        _trashedCalibrationProfiles.value = PianoConfigStore.loadTrashedCalibrationProfiles(appContext)

        val match = loadedScores.firstOrNull { it.id == loadedSettings.selectedScoreId }
            ?: loadedScores.firstOrNull()
        selectScoreInternal(match)
    }

    fun purgeExpiredTrash() {
        if (!::appContext.isInitialized) return
        _trashedScores.value = PianoConfigStore.loadTrashedScores(appContext)
        _trashedCalibrationProfiles.value = PianoConfigStore.loadTrashedCalibrationProfiles(appContext)
    }

    fun selectScore(scoreId: String) {
        val match = _scores.value.firstOrNull { it.id == scoreId } ?: return
        stop()
        selectScoreInternal(match)
        updateSettings { it.copy(selectedScoreId = match.id) }
    }

    private fun selectScoreInternal(score: PianoScore?) {
        _selectedScore.value = score
        _playback.value = PlaybackSnapshot(
            status = PlaybackStatus.IDLE,
            positionMs = 0L,
            durationMs = score?.durationMs ?: 0L,
            speed = liveSpeed,
            eventIndex = 0,
            totalEvents = score?.events?.size ?: 0
        )
    }

    fun updateSettings(mutate: (PianoSettings) -> PianoSettings) {
        val next = mutate(_settings.value)
        _settings.value = next
        liveSpeed = next.speedMultiplier
        if (::appContext.isInitialized) {
            PianoConfigStore.saveSettings(appContext, next)
        }
        _playback.value = _playback.value.copy(speed = next.speedMultiplier)
    }

    fun setSpeed(speed: Float) {
        val clamped = ((speed.coerceIn(PianoSettings.MIN_SPEED, PianoSettings.MAX_SPEED) * 20f).toInt() / 20f)
        updateSettings { it.copy(speedMultiplier = clamped) }
    }

    fun setKeyboardMode(mode: KeyboardMode) {
        if (_settings.value.keyboardMode == mode) return
        stop()
        updateSettings { it.copy(keyboardMode = mode) }
        if (::appContext.isInitialized) {
            val reloaded = PianoConfigStore.loadAllScores(appContext, mode)
            _scores.value = reloaded
            val curId = _selectedScore.value?.id ?: _settings.value.selectedScoreId
            val match = reloaded.firstOrNull { it.id == curId } ?: reloaded.firstOrNull()
            selectScoreInternal(match)
        }
    }

    fun saveCalibration(grid: CalibrationGrid) {
        val active = currentCalibrationProfile()
        saveCalibrationProfile(
            grid = grid,
            name = active.name,
            saveAsNew = false,
            keyboardMode = _settings.value.keyboardMode
        )
    }

    fun saveCalibrationProfile(
        grid: CalibrationGrid,
        name: String,
        saveAsNew: Boolean,
        keyboardMode: KeyboardMode = _settings.value.keyboardMode
    ): CalibrationProfile {
        val clamped = grid.clamped()
        val cleanName = name.trim().take(24).ifBlank { CalibrationProfile.DEFAULT_PROFILE_NAME }
        val currentList = _calibrationProfiles.value
        val activeId = _activeCalibrationProfileId.value
        val now = System.currentTimeMillis()

        val resultProfile: CalibrationProfile
        val updatedList: List<CalibrationProfile>
        if (saveAsNew || currentList.none { it.id == activeId }) {
            resultProfile = CalibrationProfile(
                id = "cal_${now}_${UUID.randomUUID().toString().take(6)}",
                name = cleanName,
                keyboardMode = keyboardMode,
                grid = clamped,
                updatedAtMs = now
            )
            updatedList = currentList + resultProfile
        } else {
            resultProfile = CalibrationProfile(
                id = activeId,
                name = cleanName,
                keyboardMode = keyboardMode,
                grid = clamped,
                updatedAtMs = now
            )
            updatedList = currentList.map { if (it.id == activeId) resultProfile else it }
        }

        _calibrationProfiles.value = updatedList
        _activeCalibrationProfileId.value = resultProfile.id
        _calibration.value = clamped
        if (::appContext.isInitialized) {
            PianoConfigStore.saveCalibrationProfiles(appContext, updatedList)
            PianoConfigStore.saveActiveCalibrationProfileId(appContext, resultProfile.id)
            PianoConfigStore.saveCalibration(appContext, clamped)
        }
        return resultProfile
    }

    fun selectCalibrationProfile(profileId: String, syncKeyboardMode: Boolean = true): CalibrationProfile? {
        val match = _calibrationProfiles.value.firstOrNull { it.id == profileId } ?: return null
        _activeCalibrationProfileId.value = match.id
        _calibration.value = match.grid.clamped()
        if (::appContext.isInitialized) {
            PianoConfigStore.saveActiveCalibrationProfileId(appContext, match.id)
            PianoConfigStore.saveCalibration(appContext, match.grid)
        }
        if (syncKeyboardMode && _settings.value.keyboardMode != match.keyboardMode) {
            setKeyboardMode(match.keyboardMode)
        }
        return match
    }

    fun createCalibrationProfile(
        name: String,
        copyFromActive: Boolean,
        keyboardMode: KeyboardMode = _settings.value.keyboardMode
    ): CalibrationProfile {
        val baseGrid = if (copyFromActive) _calibration.value else CalibrationGrid()
        return saveCalibrationProfile(
            grid = baseGrid,
            name = name,
            saveAsNew = true,
            keyboardMode = keyboardMode
        )
    }

    fun undoCreateCalibrationProfile(
        createdProfileId: String,
        previousActiveId: String,
        previousKeyboardMode: KeyboardMode
    ) {
        val current = _calibrationProfiles.value
        val remaining = current.filterNot { it.id == createdProfileId }
        if (remaining.isEmpty()) return
        val restoredActive = remaining.firstOrNull { it.id == previousActiveId } ?: remaining.first()
        _calibrationProfiles.value = remaining
        _activeCalibrationProfileId.value = restoredActive.id
        _calibration.value = restoredActive.grid.clamped()
        if (::appContext.isInitialized) {
            PianoConfigStore.saveCalibrationProfiles(appContext, remaining)
            PianoConfigStore.saveActiveCalibrationProfileId(appContext, restoredActive.id)
            PianoConfigStore.saveCalibration(appContext, restoredActive.grid)
        }
        if (_settings.value.keyboardMode != previousKeyboardMode) {
            setKeyboardMode(previousKeyboardMode)
        }
    }

    fun renameCalibrationProfile(profileId: String, newName: String): String? {
        val cleanName = newName.trim().take(24)
        if (cleanName.isBlank()) return null
        val target = _calibrationProfiles.value.firstOrNull { it.id == profileId } ?: return null
        val oldName = target.name
        if (oldName == cleanName) return null
        val updated = _calibrationProfiles.value.map {
            if (it.id == profileId) it.copy(name = cleanName, updatedAtMs = System.currentTimeMillis()) else it
        }
        _calibrationProfiles.value = updated
        if (::appContext.isInitialized) {
            PianoConfigStore.saveCalibrationProfiles(appContext, updated)
        }
        return oldName
    }

    fun deleteCalibrationProfile(profileId: String): DeletedCalibrationProfileRecord? {
        val list = _calibrationProfiles.value
        if (list.size <= 1) return null
        val idx = list.indexOfFirst { it.id == profileId }
        if (idx < 0) return null
        val removed = list[idx]
        val wasActive = _activeCalibrationProfileId.value == profileId
        val remaining = list.filterNot { it.id == profileId }
        _calibrationProfiles.value = remaining
        val nextActive = if (wasActive) {
            remaining[idx.coerceAtMost(remaining.lastIndex)]
        } else {
            remaining.firstOrNull { it.id == _activeCalibrationProfileId.value } ?: remaining.first()
        }
        _activeCalibrationProfileId.value = nextActive.id
        _calibration.value = nextActive.grid.clamped()
        if (::appContext.isInitialized) {
            PianoConfigStore.saveCalibrationProfiles(appContext, remaining)
            PianoConfigStore.saveActiveCalibrationProfileId(appContext, nextActive.id)
            PianoConfigStore.saveCalibration(appContext, nextActive.grid)
            val trashEntry = TrashedCalibrationProfileEntry(
                profile = removed,
                deletedAtMs = System.currentTimeMillis()
            )
            val updatedTrash = listOf(trashEntry) +
                PianoConfigStore.loadTrashedCalibrationProfiles(appContext)
                    .filterNot { it.profile.id == removed.id }
            PianoConfigStore.saveTrashedCalibrationProfiles(appContext, updatedTrash)
            _trashedCalibrationProfiles.value = updatedTrash
        }
        return DeletedCalibrationProfileRecord(removed, idx, wasActive)
    }

    fun restoreDeletedCalibrationProfile(record: DeletedCalibrationProfileRecord) {
        val current = _calibrationProfiles.value.toMutableList()
        if (current.none { it.id == record.profile.id }) {
            val insertIdx = record.index.coerceIn(0, current.size)
            current.add(insertIdx, record.profile)
            _calibrationProfiles.value = current
        }
        if (record.wasActive) {
            _activeCalibrationProfileId.value = record.profile.id
            _calibration.value = record.profile.grid.clamped()
        }
        if (::appContext.isInitialized) {
            PianoConfigStore.saveCalibrationProfiles(appContext, _calibrationProfiles.value)
            if (record.wasActive) {
                PianoConfigStore.saveActiveCalibrationProfileId(appContext, record.profile.id)
                PianoConfigStore.saveCalibration(appContext, record.profile.grid)
            }
            val updatedTrash = _trashedCalibrationProfiles.value.filterNot { it.profile.id == record.profile.id }
            PianoConfigStore.saveTrashedCalibrationProfiles(appContext, updatedTrash)
            _trashedCalibrationProfiles.value = updatedTrash
        }
    }

    fun restoreCalibrationProfileFromTrash(entry: TrashedCalibrationProfileEntry): Boolean {
        if (!::appContext.isInitialized) return false
        val current = _calibrationProfiles.value.toMutableList()
        if (current.none { it.id == entry.profile.id }) {
            current.add(entry.profile)
            _calibrationProfiles.value = current
            PianoConfigStore.saveCalibrationProfiles(appContext, current)
        }
        val updatedTrash = _trashedCalibrationProfiles.value.filterNot { it.profile.id == entry.profile.id }
        PianoConfigStore.saveTrashedCalibrationProfiles(appContext, updatedTrash)
        _trashedCalibrationProfiles.value = updatedTrash
        return true
    }

    fun undoRestoreCalibrationProfileFromTrash(entry: TrashedCalibrationProfileEntry) {
        if (!::appContext.isInitialized) return
        val list = _calibrationProfiles.value
        if (list.size > 1) {
            val remaining = list.filterNot { it.id == entry.profile.id }
            _calibrationProfiles.value = remaining
            if (_activeCalibrationProfileId.value == entry.profile.id) {
                val fallback = remaining.first()
                _activeCalibrationProfileId.value = fallback.id
                _calibration.value = fallback.grid.clamped()
                PianoConfigStore.saveActiveCalibrationProfileId(appContext, fallback.id)
                PianoConfigStore.saveCalibration(appContext, fallback.grid)
            }
            PianoConfigStore.saveCalibrationProfiles(appContext, remaining)
        }
        val updatedTrash = (listOf(entry) + _trashedCalibrationProfiles.value.filterNot { it.profile.id == entry.profile.id })
            .sortedByDescending { it.deletedAtMs }
        PianoConfigStore.saveTrashedCalibrationProfiles(appContext, updatedTrash)
        _trashedCalibrationProfiles.value = updatedTrash
    }

    fun permanentlyDeleteTrashedCalibrationProfile(entry: TrashedCalibrationProfileEntry) {
        if (!::appContext.isInitialized) return
        val updatedTrash = _trashedCalibrationProfiles.value.filterNot { it.profile.id == entry.profile.id }
        PianoConfigStore.saveTrashedCalibrationProfiles(appContext, updatedTrash)
        _trashedCalibrationProfiles.value = updatedTrash
    }

    fun reinsertTrashedCalibrationProfile(entry: TrashedCalibrationProfileEntry) {
        if (!::appContext.isInitialized) return
        val updatedTrash = (listOf(entry) + _trashedCalibrationProfiles.value.filterNot { it.profile.id == entry.profile.id })
            .sortedByDescending { it.deletedAtMs }
        PianoConfigStore.saveTrashedCalibrationProfiles(appContext, updatedTrash)
        _trashedCalibrationProfiles.value = updatedTrash
    }

    fun emptyCalibrationProfileTrash(): List<TrashedCalibrationProfileEntry> {
        val snapshot = _trashedCalibrationProfiles.value
        if (!::appContext.isInitialized || snapshot.isEmpty()) return emptyList()
        PianoConfigStore.saveTrashedCalibrationProfiles(appContext, emptyList())
        _trashedCalibrationProfiles.value = emptyList()
        return snapshot
    }

    fun restoreCalibrationProfileTrashSnapshot(snapshot: List<TrashedCalibrationProfileEntry>) {
        if (!::appContext.isInitialized || snapshot.isEmpty()) return
        val merged = (snapshot + _trashedCalibrationProfiles.value)
            .distinctBy { it.profile.id }
            .sortedByDescending { it.deletedAtMs }
        PianoConfigStore.saveTrashedCalibrationProfiles(appContext, merged)
        _trashedCalibrationProfiles.value = merged
    }

    fun resetCalibration(): CalibrationProfile {
        val active = currentCalibrationProfile()
        saveCalibrationProfile(
            grid = CalibrationGrid(),
            name = active.name,
            saveAsNew = false,
            keyboardMode = active.keyboardMode
        )
        return active
    }

    fun restoreCalibrationProfileSnapshot(snapshot: CalibrationProfile) {
        val current = _calibrationProfiles.value
        val updated = if (current.any { it.id == snapshot.id }) {
            current.map { if (it.id == snapshot.id) snapshot else it }
        } else {
            current + snapshot
        }
        _calibrationProfiles.value = updated
        if (_activeCalibrationProfileId.value == snapshot.id) {
            _calibration.value = snapshot.grid.clamped()
        }
        if (::appContext.isInitialized) {
            PianoConfigStore.saveCalibrationProfiles(appContext, updated)
            if (_activeCalibrationProfileId.value == snapshot.id) {
                PianoConfigStore.saveCalibration(appContext, snapshot.grid)
            }
        }
    }

    fun setOverlayMode(mode: OverlayMode) {
        _overlayMode.value = mode
    }

    fun probeRpcAsync(onResult: ((RpcConnectionProbe) -> Unit)? = null) {
        val cfg = _settings.value
        scope.launch {
            val res = rpcClient.probe(cfg.rpcHost, cfg.rpcPort, cfg.rpcToken)
            _probeState.value = res
            onResult?.invoke(res)
        }
    }

    fun testTapKey(keyId: String, gridOverride: CalibrationGrid? = null, onDone: ((Result<Unit>) -> Unit)? = null) {
        val cfg = _settings.value
        val cal = gridOverride ?: _calibration.value
        val (w, h) = getDisplayPixels()
        val (px, py) = cal.toScreenPixel(keyId, w, h)
        scope.launch {
            val res = rpcClient.sendTapBatch(
                cfg.rpcHost,
                cfg.rpcPort,
                cfg.rpcToken,
                listOf(RpcTapCmd(px, py, max(cfg.minPressMs, 45L)))
            )
            onDone?.invoke(res)
        }
    }

    fun importScore(
        fileName: String,
        inputStream: InputStream,
        targetMode: KeyboardMode = _settings.value.keyboardMode,
        onDone: (Result<PianoScore>) -> Unit
    ) {
        scope.launch {
            try {
                val score = inputStream.use { ScoreConverter.importFromStream(fileName, it, targetMode) }
                PianoConfigStore.saveImportedScore(appContext, score, targetMode)
                if (_settings.value.keyboardMode != targetMode) {
                    updateSettings { it.copy(keyboardMode = targetMode) }
                }
                val updated = PianoConfigStore.loadAllScores(appContext, targetMode)
                _scores.value = updated
                stop()
                selectScoreInternal(score)
                updateSettings { it.copy(selectedScoreId = score.id) }
                onDone(Result.success(score))
            } catch (t: Throwable) {
                onDone(Result.failure(t))
            }
        }
    }

    fun undoImportScore(
        scoreId: String,
        importedMode: KeyboardMode,
        previousMode: KeyboardMode,
        previousSelectedScoreId: String?
    ) {
        if (!::appContext.isInitialized) return
        PianoConfigStore.deleteImportedScore(appContext, scoreId, importedMode)
        if (_settings.value.keyboardMode != previousMode) {
            updateSettings { it.copy(keyboardMode = previousMode) }
        }
        val reloaded = PianoConfigStore.loadAllScores(appContext, _settings.value.keyboardMode)
        _scores.value = reloaded
        val fallback = previousSelectedScoreId?.let { id -> reloaded.firstOrNull { it.id == id } }
            ?: reloaded.firstOrNull()
        stop()
        selectScoreInternal(fallback)
        if (fallback != null) {
            updateSettings { it.copy(selectedScoreId = fallback.id) }
        }
    }

    fun deleteScore(scoreId: String): DeletedScoreRecord? {
        val currentMode = _settings.value.keyboardMode
        val target = _scores.value.firstOrNull { it.id == scoreId } ?: return null
        val wasSelected = _selectedScore.value?.id == scoreId
        if (target.isBuiltIn) {
            PianoConfigStore.hideBuiltInScore(appContext, scoreId, currentMode)
        } else {
            if (!PianoConfigStore.deleteImportedScore(appContext, scoreId, currentMode)) return null
        }
        val trashEntry = TrashedScoreEntry(
            score = target,
            mode = currentMode,
            deletedAtMs = System.currentTimeMillis(),
            wasBuiltIn = target.isBuiltIn
        )
        PianoConfigStore.saveTrashedScore(appContext, trashEntry)
        _trashedScores.value = PianoConfigStore.loadTrashedScores(appContext)
        val updated = PianoConfigStore.loadAllScores(appContext, currentMode)
        _scores.value = updated
        if (wasSelected) {
            stop()
            val fallback = updated.firstOrNull()
            selectScoreInternal(fallback)
            if (fallback != null) {
                updateSettings { it.copy(selectedScoreId = fallback.id) }
            }
        }
        return DeletedScoreRecord(target, currentMode, wasSelected)
    }

    fun restoreDeletedScore(record: DeletedScoreRecord) {
        if (!::appContext.isInitialized) return
        if (record.score.isBuiltIn) {
            PianoConfigStore.unhideBuiltInScore(appContext, record.score.id, record.mode)
        } else {
            PianoConfigStore.saveImportedScore(appContext, record.score, record.mode)
        }
        PianoConfigStore.removeTrashedScore(appContext, record.score.id, record.mode)
        _trashedScores.value = PianoConfigStore.loadTrashedScores(appContext)
        val currentMode = _settings.value.keyboardMode
        if (currentMode == record.mode) {
            val updated = PianoConfigStore.loadAllScores(appContext, currentMode)
            _scores.value = updated
            if (record.wasSelected || _selectedScore.value == null) {
                val restored = updated.firstOrNull { it.id == record.score.id } ?: return
                stop()
                selectScoreInternal(restored)
                updateSettings { it.copy(selectedScoreId = restored.id) }
            }
        }
    }

    fun restoreScoreFromTrash(entry: TrashedScoreEntry) {
        if (!::appContext.isInitialized) return
        if (entry.wasBuiltIn) {
            PianoConfigStore.unhideBuiltInScore(appContext, entry.score.id, entry.mode)
        } else {
            PianoConfigStore.saveImportedScore(appContext, entry.score, entry.mode)
        }
        PianoConfigStore.removeTrashedScore(appContext, entry.score.id, entry.mode)
        _trashedScores.value = PianoConfigStore.loadTrashedScores(appContext)
        val currentMode = _settings.value.keyboardMode
        if (currentMode == entry.mode) {
            val updated = PianoConfigStore.loadAllScores(appContext, currentMode)
            _scores.value = updated
            if (_selectedScore.value == null && updated.isNotEmpty()) {
                val restored = updated.firstOrNull { it.id == entry.score.id } ?: updated.first()
                selectScoreInternal(restored)
                updateSettings { it.copy(selectedScoreId = restored.id) }
            }
        }
    }

    fun undoRestoreScoreFromTrash(entry: TrashedScoreEntry) {
        if (!::appContext.isInitialized) return
        val wasSelected = _selectedScore.value?.id == entry.score.id && _settings.value.keyboardMode == entry.mode
        if (entry.wasBuiltIn) {
            PianoConfigStore.hideBuiltInScore(appContext, entry.score.id, entry.mode)
        } else {
            PianoConfigStore.deleteImportedScore(appContext, entry.score.id, entry.mode)
        }
        PianoConfigStore.saveTrashedScore(appContext, entry)
        _trashedScores.value = PianoConfigStore.loadTrashedScores(appContext)
        if (_settings.value.keyboardMode == entry.mode) {
            val updated = PianoConfigStore.loadAllScores(appContext, entry.mode)
            _scores.value = updated
            if (wasSelected) {
                stop()
                val fallback = updated.firstOrNull()
                selectScoreInternal(fallback)
                if (fallback != null) {
                    updateSettings { it.copy(selectedScoreId = fallback.id) }
                }
            }
        }
    }

    fun permanentlyDeleteTrashedScore(entry: TrashedScoreEntry) {
        if (!::appContext.isInitialized) return
        PianoConfigStore.removeTrashedScore(appContext, entry.score.id, entry.mode)
        _trashedScores.value = PianoConfigStore.loadTrashedScores(appContext)
    }

    fun reinsertTrashedScore(entry: TrashedScoreEntry) {
        if (!::appContext.isInitialized) return
        PianoConfigStore.saveTrashedScore(appContext, entry)
        _trashedScores.value = PianoConfigStore.loadTrashedScores(appContext)
    }

    fun emptyScoreTrash(): List<TrashedScoreEntry> {
        if (!::appContext.isInitialized) return emptyList()
        val snapshot = _trashedScores.value
        if (snapshot.isEmpty()) return emptyList()
        PianoConfigStore.clearTrashedScores(appContext)
        _trashedScores.value = emptyList()
        return snapshot
    }

    fun restoreScoreTrashSnapshot(snapshot: List<TrashedScoreEntry>) {
        if (!::appContext.isInitialized || snapshot.isEmpty()) return
        val merged = (snapshot + _trashedScores.value)
            .distinctBy { it.storageKey }
            .sortedByDescending { it.deletedAtMs }
        PianoConfigStore.replaceTrashedScores(appContext, merged)
        _trashedScores.value = PianoConfigStore.loadTrashedScores(appContext)
    }

    fun deleteImportedScore(scoreId: String): DeletedScoreRecord? = deleteScore(scoreId)

    fun restoreBuiltInScores() {
        if (!::appContext.isInitialized) return
        val currentMode = _settings.value.keyboardMode
        PianoConfigStore.restoreHiddenBuiltInScores(appContext, currentMode)
        val updated = PianoConfigStore.loadAllScores(appContext, currentMode)
        _scores.value = updated
        if (_selectedScore.value == null && updated.isNotEmpty()) {
            selectScoreInternal(updated.first())
            updateSettings { it.copy(selectedScoreId = updated.first().id) }
        }
    }

    fun exportSelectedScoreBundle(): ExportBundleSummary? {
        val score = _selectedScore.value ?: return null
        val (w, h) = getDisplayPixels()
        return ClickBundleExporter.exportBundle(
            score = score,
            grid = _calibration.value,
            settings = _settings.value,
            screenW = w,
            screenH = h,
            speedMultiplier = liveSpeed
        )
    }

    fun togglePlayPause() {
        when (_playback.value.status) {
            PlaybackStatus.PLAYING -> pause()
            PlaybackStatus.PAUSED -> resume()
            PlaybackStatus.IDLE, PlaybackStatus.ERROR -> startFrom(_playback.value.positionMs)
        }
    }

    fun pause() {
        if (_playback.value.status != PlaybackStatus.PLAYING) return
        playJob?.cancel()
        playJob = null
        _playback.value = _playback.value.copy(
            status = PlaybackStatus.PAUSED,
            activeKeys = emptySet(),
            message = "已暂停"
        )
    }

    fun resume() {
        if (_playback.value.status != PlaybackStatus.PAUSED) return
        startFrom(_playback.value.positionMs)
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        val score = _selectedScore.value
        _playback.value = PlaybackSnapshot(
            status = PlaybackStatus.IDLE,
            positionMs = 0L,
            durationMs = score?.durationMs ?: 0L,
            speed = liveSpeed,
            eventIndex = 0,
            totalEvents = score?.events?.size ?: 0,
            activeKeys = emptySet(),
            message = ""
        )
    }

    fun seekTo(positionMs: Long) {
        val score = _selectedScore.value ?: return
        val clamped = positionMs.coerceIn(0L, score.durationMs)
        if (_playback.value.status == PlaybackStatus.PLAYING) {
            seekRequestMs = clamped
        } else {
            val nextIdx = findEventIndexAt(score.events, clamped)
            _playback.value = _playback.value.copy(
                positionMs = clamped,
                eventIndex = nextIdx,
                activeKeys = emptySet()
            )
        }
    }

    private fun startFrom(startPosMs: Long) {
        val score = _selectedScore.value ?: return
        val cfg = _settings.value
        if (cfg.rpcToken.isBlank()) {
            _playback.value = _playback.value.copy(
                status = PlaybackStatus.ERROR,
                message = "请先在设置中填写连点器 Access Token"
            )
            return
        }

        playJob?.cancel()
        playJob = scope.launch {
            val probe = rpcClient.probe(cfg.rpcHost, cfg.rpcPort, cfg.rpcToken)
            _probeState.value = probe
            if (!probe.ok) {
                _playback.value = _playback.value.copy(
                    status = PlaybackStatus.ERROR,
                    message = probe.error
                )
                return@launch
            }
            if (!probe.shizukuConnected) {
                _playback.value = _playback.value.copy(
                    status = PlaybackStatus.ERROR,
                    message = "连点器 Shizuku 未连接，请先在连点器中完成授权与校准"
                )
                return@launch
            }

            val events = score.events
            if (events.isEmpty()) return@launch
            val nextSameKeyDelta = precomputeNextSameKeyScoreDelta(events)
            val startPos = if (startPosMs >= score.durationMs) 0L else startPosMs.coerceAtLeast(0L)
            var idx = findEventIndexAt(events, startPos)

            var songCursorMs = startPos.toDouble()
            var lastMonoNs = SystemClock.elapsedRealtimeNanos()
            val activeSlots = mutableListOf<Pair<String, Long>>() // (keyId, realReleaseMs)
            val lastReleaseRealMs = HashMap<String, Long>()

            _playback.value = _playback.value.copy(
                status = PlaybackStatus.PLAYING,
                positionMs = startPos,
                durationMs = score.durationMs,
                speed = liveSpeed,
                eventIndex = idx,
                totalEvents = events.size,
                message = ""
            )

            while (isActive && idx < events.size) {
                val pendingSeek = seekRequestMs
                if (pendingSeek != null) {
                    seekRequestMs = null
                    songCursorMs = pendingSeek.toDouble()
                    idx = findEventIndexAt(events, pendingSeek)
                    lastMonoNs = SystemClock.elapsedRealtimeNanos()
                    activeSlots.clear()
                    lastReleaseRealMs.clear()
                    continue
                }

                val nowNs = SystemClock.elapsedRealtimeNanos()
                val elapsedRealMs = max(0L, nowNs - lastMonoNs) / 1_000_000.0
                lastMonoNs = nowNs
                val curSpeed = liveSpeed.coerceIn(PianoSettings.MIN_SPEED, PianoSettings.MAX_SPEED)
                songCursorMs += elapsedRealMs * curSpeed

                val ev = events[idx]
                if (songCursorMs + 1.0 < ev.tMs) {
                    val nowReal = SystemClock.elapsedRealtime()
                    activeSlots.removeAll { it.second <= nowReal }
                    _playback.value = _playback.value.copy(
                        positionMs = songCursorMs.toLong().coerceIn(0L, score.durationMs),
                        speed = curSpeed,
                        eventIndex = idx,
                        activeKeys = activeSlots.map { it.first }.toSet()
                    )
                    val waitRealMs = ((ev.tMs - songCursorMs) / curSpeed).toLong()
                    val sleepMs = when {
                        waitRealMs > 18L -> 12L
                        waitRealMs > 3L -> waitRealMs - 2L
                        else -> 1L
                    }
                    Thread.sleep(sleepMs)
                    continue
                }

                // Dispatch all events due by current cursor (normally 1 event; avoids drift)
                val curCfg = _settings.value
                val cal = _calibration.value
                val (dispW, dispH) = getDisplayPixels()
                val minPress = curCfg.minPressMs.coerceAtLeast(PianoSettings.FLOOR_PRESS_MS)
                val minGap = curCfg.minRestrikeGapMs.coerceAtLeast(PianoSettings.FLOOR_RESTRIKE_GAP_MS)
                val maxPoly = curCfg.maxPolyphony.coerceIn(4, 14)

                while (idx < events.size && events[idx].tMs <= songCursorMs + 1.0) {
                    val curEv = events[idx]
                    val nextDeltaMap = nextSameKeyDelta[idx]
                    val nowReal = SystemClock.elapsedRealtime()
                    activeSlots.removeAll { it.second <= nowReal }

                    val batch = ArrayList<RpcTapCmd>(curEv.keys.size)
                    val dispatchedKeys = ArrayList<String>(curEv.keys.size)

                    for (k in curEv.keys) {
                        if (activeSlots.size + batch.size >= maxPoly) break
                        val prevRel = lastReleaseRealMs[k]
                        // Only drop if hardware gap is truly below safe unmerge threshold (prevents 2-3ms jitter false-drops)
                        val hardFloorGap = (minGap - 12L).coerceAtLeast(25L)
                        if (prevRel != null && nowReal < prevRel + hardFloorGap) {
                            continue
                        }
                        val baseRealDur = (curEv.durMs / curSpeed).roundToLong()
                            .coerceIn(minPress, curCfg.maxTapHoldMs)
                        val deltaScoreNext = nextDeltaMap[k]
                        val dur = if (deltaScoreNext != null) {
                            val maxAllowed = (deltaScoreNext / curSpeed).roundToLong() - (minGap + 6L)
                            minOf(baseRealDur, max(minPress, maxAllowed))
                        } else {
                            baseRealDur
                        }
                        val (px, py) = cal.toScreenPixel(k, dispW, dispH)
                        batch += RpcTapCmd(px, py, dur)
                        dispatchedKeys += k
                        val relReal = nowReal + dur
                        activeSlots += k to relReal
                        lastReleaseRealMs[k] = relReal
                    }

                    if (batch.isNotEmpty()) {
                        val sendRes = rpcClient.sendTapBatch(curCfg.rpcHost, curCfg.rpcPort, curCfg.rpcToken, batch)
                        if (sendRes.isFailure) {
                            _playback.value = _playback.value.copy(
                                status = PlaybackStatus.ERROR,
                                activeKeys = emptySet(),
                                message = sendRes.exceptionOrNull()?.message ?: "RPC 发送失败"
                            )
                            return@launch
                        }
                    }
                    idx++
                }

                val nowReal = SystemClock.elapsedRealtime()
                activeSlots.removeAll { it.second <= nowReal }
                _playback.value = _playback.value.copy(
                    positionMs = songCursorMs.toLong().coerceIn(0L, score.durationMs),
                    speed = curSpeed,
                    eventIndex = idx,
                    activeKeys = activeSlots.map { it.first }.toSet()
                )
            }

            if (isActive && idx >= events.size) {
                // Wait briefly for tail notes' visual indicator to settle, then return to IDLE
                Thread.sleep(160L)
                _playback.value = _playback.value.copy(
                    status = PlaybackStatus.IDLE,
                    positionMs = 0L,
                    eventIndex = 0,
                    activeKeys = emptySet(),
                    message = "演奏完成"
                )
            }
        }
    }

    private fun precomputeNextSameKeyScoreDelta(events: List<PianoNoteEvent>): List<Map<String, Long>> {
        val result = Array<HashMap<String, Long>>(events.size) { HashMap() }
        val nextSeenByKey = HashMap<String, Long>()
        for (i in events.indices.reversed()) {
            val ev = events[i]
            val map = result[i]
            for (k in ev.keys) {
                val nextT = nextSeenByKey[k]
                if (nextT != null) {
                    map[k] = (nextT - ev.tMs).coerceAtLeast(0L)
                }
                nextSeenByKey[k] = ev.tMs
            }
        }
        return result.toList()
    }

    private fun findEventIndexAt(events: List<PianoNoteEvent>, posMs: Long): Int {
        var lo = 0
        var hi = events.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (events[mid].tMs < posMs) lo = mid + 1 else hi = mid
        }
        return lo
    }

    @Suppress("DEPRECATION")
    fun getDisplayPixels(): Pair<Int, Int> {
        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            Pair(b.width().coerceAtLeast(1), b.height().coerceAtLeast(1))
        } else {
            val dm = appContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
            val m = DisplayMetrics()
            display?.getRealMetrics(m)
            Pair(m.widthPixels.coerceAtLeast(1), m.heightPixels.coerceAtLeast(1))
        }
    }
}
