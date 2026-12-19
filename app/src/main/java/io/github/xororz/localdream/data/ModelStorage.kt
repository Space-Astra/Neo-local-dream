package io.github.xororz.localdream.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.storage.modelstorage.ModelMoveJournal
import io.github.xororz.localdream.data.storage.modelstorage.ModelMoveNameChecker
import io.github.xororz.localdream.data.storage.modelstorage.ModelMoveTree
import io.github.xororz.localdream.data.storage.modelstorage.ModelStorageLayout
import io.github.xororz.localdream.data.storage.modelstorage.MoveGate
import io.github.xororz.localdream.data.storage.modelstorage.MoveJournalHandle
import io.github.xororz.localdream.data.storage.modelstorage.MoveProgress
import io.github.xororz.localdream.data.storage.modelstorage.MoveStateRules
import io.github.xororz.localdream.data.storage.modelstorage.StorageLocationRules
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.ModelDownloadService
import io.github.xororz.localdream.service.ModelMoveService
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Where models live. Every model, embedding and download path is built from
 * [root], so a place that computes its own path from `filesDir` would put its
 * files where nothing else looks.
 *
 * - [Location.INTERNAL] (default): `filesDir`, private to the app. Exactly the
 *   paths used before this setting existed, so nothing moves for anyone who
 *   never opens it.
 * - [Location.DOWNLOADS]: `Download/LocalDream`, visible in file managers and
 *   kept after uninstall. Other apps holding All files access can use the same
 *   models without downloading them again. Needs All files access
 *   (Android 11+), asked for only when someone picks it. Shared storage
 *   ignores letter case, unlike app storage ([ignoresCase]).
 *
 * The layout under either root is the same, and other apps may read it:
 * - `models/<model id>/` - one folder per model, with its marker files
 *   (`finished`, `npucustom`, `SDXL`, `ZIMAGE`, ...)
 * - `embeddings/` - textual-inversion `.safetensors`
 * - `temp_downloads/` - download scratch, not a model
 *
 * Only data lives here. The backend and QNN libraries stay in internal storage:
 * shared storage is mounted noexec.
 */
object ModelStorage {
    private const val TAG = "ModelStorage"

    /** The folder under Download/ used by [Location.DOWNLOADS]. */
    const val PUBLIC_FOLDER = "LocalDream"

    enum class Location { INTERNAL, DOWNLOADS }

    sealed class MoveState {
        object Idle : MoveState()
        data class Moving(val doneBytes: Long, val totalBytes: Long) : MoveState()
        object Done : MoveState()
        data class Failed(val message: String) : MoveState()
    }

    private val _moveState = MutableStateFlow<MoveState>(MoveState.Idle)
    val moveState: StateFlow<MoveState> = _moveState

    // Not tied to a screen: leaving Settings must not cancel a move halfway.
    private val moveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // A move and anything that reads or writes model files exclude each other
    // through this gate: startMove() checks [isBusy] and enters it under the
    // lock, and BackendService publishes its Starting state through [unlessMoving].
    private val gate = MoveGate()

    @Volatile private var cached: Location? = null

    @Volatile private var publicAvailable: Boolean? = null

    // Set once any move starts in this process: only a move an earlier
    // process was killed in is resumed on its own.
    @Volatile private var moveStarted = false

    @Volatile private var seenAccess: Boolean? = null

    private fun prefs(context: Context) = context.getSharedPreferences(ModelStorageLayout.PREFS, Context.MODE_PRIVATE)

    fun location(context: Context): Location = cached ?: run {
        val raw = prefs(context).getString(ModelStorageLayout.KEY_LOCATION, null)
        StorageLocationRules.parseLocation(raw).also { cached = it }
    }

    private fun setLocation(context: Context, value: Location) {
        prefs(context).edit(commit = true) { putString(ModelStorageLayout.KEY_LOCATION, value.name) }
        cached = value
    }

    fun other(location: Location): Location = StorageLocationRules.other(location)

    fun rootFor(context: Context, location: Location): File = when (location) {
        Location.INTERNAL -> context.filesDir

        Location.DOWNLOADS -> File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            PUBLIC_FOLDER,
        )
    }

    fun root(context: Context): File = rootFor(context, location(context))

    fun modelsDir(context: Context): File = File(root(context), ModelStorageLayout.MODELS_DIR).apply {
        if (!exists()) mkdirs()
    }

    fun embeddingsDir(context: Context): File = File(root(context), "embeddings")

    fun lorasDir(context: Context): File = File(root(context), ModelStorageLayout.LORAS_DIR)

    fun sharedBlobsDir(context: Context): File = File(root(context), ModelStorageLayout.SHARED_BLOBS_DIR)

    // Beside models/ so an extracted download is renamed into place, not
    // copied: a rename between internal and shared storage fails.
    fun tempDownloadsDir(context: Context): File = File(root(context), ModelStorageLayout.TEMP_DIR)

    /**
     * Whether names that differ only in letter case are the same file at the
     * current location. Shared storage ignores case, so a model id checked
     * case-sensitively there can still land on another model's folder.
     */
    fun ignoresCase(context: Context): Boolean = StorageLocationRules.ignoresCase(location(context))

    /**
     * Whether this build can offer [Location.DOWNLOADS] at all: only the
     * GitHub build declares All files access (`src/basic/AndroidManifest.xml`),
     * because Google Play restricts it. Fixed per build, so asked once.
     */
    fun isPublicStorageAvailable(context: Context): Boolean = publicAvailable ?: runCatching {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
            .contains(Manifest.permission.MANAGE_EXTERNAL_STORAGE)
    }.getOrDefault(false).also { publicAvailable = it }

    // A build without the permission still shows the choice if models are
    // already in Download/, so they can be moved back.
    fun isChoiceShown(context: Context): Boolean = StorageLocationRules.isChoiceShown(isPublicStorageAvailable(context)) { location(context) }

    fun isPublicStorageSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun hasAllFilesAccess(): Boolean = isPublicStorageSupported() &&
        // Throws when no primary volume is mounted; no volume is no access.
        runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)

    /** Download/LocalDream is selected but All files access has been turned off since. */
    fun isAccessLost(context: Context): Boolean = StorageLocationRules.isAccessLost(location(context)) { hasAllFilesAccess() }

    /**
     * All files access when it changed since the last call while models live in
     * Download/LocalDream, else null. It is switched in system settings, outside
     * the app, so the model list has to be rescanned when it flips. The first
     * call reports only missing access.
     */
    fun pollAccessChange(context: Context): Boolean? {
        val result = StorageLocationRules.reduceAccessPoll(location(context), seenAccess) {
            hasAllFilesAccess()
        }
        seenAccess = result.seenAccess
        return result.reportedAccess
    }

    /**
     * Settings pages that grant All files access, best first. Some devices
     * have no per-app page; the list of all apps is the fallback.
     */
    fun allFilesAccessIntents(context: Context): List<Intent> = listOf(
        Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            "package:${context.packageName}".toUri(),
        ),
        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
    )

    /** The target of a move that started and never finished, or null. */
    fun pendingMove(context: Context): Location? = StorageLocationRules.parsePendingMove(
        prefs(context).getString(ModelStorageLayout.KEY_MOVING_TO, null),
    )

    /** Bytes of models and embeddings at [location]. */
    fun sizeAt(context: Context, location: Location): Long {
        val root = rootFor(context, location)
        return ModelStorageLayout.movedDirs.sumOf { sub ->
            File(root, sub).walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }

    /** Whether a download or a backend is using the model files right now. */
    fun isBusy(): Boolean {
        val download = ModelDownloadService.downloadState.value
        val backend = BackendService.backendState.value
        return download is ModelDownloadService.DownloadState.Downloading ||
            download is ModelDownloadService.DownloadState.Extracting ||
            backend is BackendService.BackendState.Starting ||
            backend is BackendService.BackendState.Running
    }

    /**
     * Runs [block] unless models are being moved, and returns null if they
     * are. [block] must publish the state [isBusy] looks at, so a move that
     * starts afterwards sees it.
     */
    fun <T> unlessMoving(block: () -> T): T? = gate.unlessMoving(block)

    /**
     * Moves every model and embedding to [to] in the background, then switches
     * to it. Progress and the outcome are published on [moveState]. Returns
     * false, and does nothing, while a move runs or the models are in use.
     *
     * Resumable: the target is recorded before the first file moves, and the
     * one file that may sit on both sides after an interruption is named in a
     * journal, so running it again finishes the job ([pendingMove]). Moving
     * to the location an unfinished move started from brings the moved files
     * back.
     */
    fun startMove(context: Context, to: Location): Boolean {
        val app = context.applicationContext
        val started = gate.tryEnterMove(isBusy = { isBusy() }) {
            moveStarted = true
            _moveState.value = MoveStateRules.started()
        }
        if (!started) return false
        // A multi-gigabyte copy outlives the screen; without a foreground
        // service the process may be frozen or killed once the app is left.
        runCatching { ContextCompat.startForegroundService(app, Intent(app, ModelMoveService::class.java)) }
            .onFailure { Log.w(TAG, "moving without a foreground service", it) }
        moveScope.launch {
            val result = try {
                move(app, to)
                MoveStateRules.completed()
            } catch (e: Exception) {
                Log.e(TAG, "move to $to failed", e)
                MoveStateRules.failed(e)
            }
            gate.exitMove { _moveState.value = result }
        }
        return true
    }

    /**
     * Finishes a move the app was killed in, once nothing uses the models.
     * Only one try per process: a move that fails again is left to Settings,
     * where it can be retried or turned around.
     */
    fun resumePendingMove(context: Context) {
        if (moveStarted) return
        val to = pendingMove(context) ?: return
        startMove(context, to)
    }

    fun clearMoveState() {
        MoveStateRules.cleared(_moveState.value)?.let { _moveState.value = it }
    }

    private fun move(context: Context, to: Location) {
        // Either direction reads or writes Download/LocalDream.
        if (!hasAllFilesAccess()) throw IOException(context.getString(R.string.model_storage_no_access))

        val from = other(to)
        val src = rootFor(context, from)
        val dst = rootFor(context, to)
        val journal = MoveJournal(File(context.noBackupFilesDir, ModelStorageLayout.JOURNAL))
        val resuming = pendingMove(context) != null
        ModelMoveNameChecker.check(context, src, dst, to, resuming) { name, ignoreCase ->
            ModelRepository.isReservedModelId(name, ignoreCase)
        }
        if (!resuming) journal.clear()
        prefs(context).edit(commit = true) { putString(ModelStorageLayout.KEY_MOVING_TO, to.name) }

        dst.mkdirs()
        if (to == Location.DOWNLOADS) {
            // Nothing here is a picture; keep the gallery from scanning gigabytes.
            File(dst, ".nomedia").takeIf { !it.exists() }?.createNewFile()
        }

        // Download scratch is not worth moving.
        File(src, ModelStorageLayout.TEMP_DIR).deleteRecursively()

        var progress = MoveProgress(0, sizeAt(context, from))
        for (sub in ModelStorageLayout.movedDirs) {
            val dir = File(src, sub)
            if (!dir.exists()) continue
            moveTree(dir, File(dst, sub), journal) { n ->
                progress = progress.advance(n)
                _moveState.value = progress.toMoveState()
            }
        }

        setLocation(context, to)
        prefs(context).edit(commit = true) { remove(ModelStorageLayout.KEY_MOVING_TO) }
        Log.i(TAG, "moved ${progress.doneBytes shr 20} MB $src -> $dst")
    }

    internal fun moveTree(
        src: File,
        dst: File,
        journal: MoveJournal,
        rename: (File, File) -> Boolean = { from, to -> from.renameTo(to) },
        onBytes: (Long) -> Unit,
    ) {
        ModelMoveTree.move(src, dst, journal, rename, onBytes)
    }

    internal class MoveJournal(file: File) : MoveJournalHandle {
        private val delegate = ModelMoveJournal(file)

        override fun record(a: File, b: File) = delegate.record(a, b)

        override fun names(a: File, b: File): Boolean = delegate.names(a, b)

        override fun clear() = delegate.clear()
    }
}
