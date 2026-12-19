package io.github.xororz.localdream.data.storage.modelstorage

/**
 * Preferences keys and the on-disk layout shared by [io.github.xororz.localdream.data.ModelStorage]
 * and its move helpers. Both storage roots use the same layout.
 */
internal object ModelStorageLayout {
    // A file of its own so backups can leave it out (res/xml/backup_rules.xml,
    // data_extraction_rules.xml): where the models are is a fact about this
    // device, and restoring it elsewhere would point the app at a folder it
    // cannot read, or start a stale move.
    const val PREFS = "model_storage"
    const val KEY_LOCATION = "location"
    const val KEY_MOVING_TO = "moving_to"

    // In noBackupFilesDir, see MoveJournal.
    const val JOURNAL = "model_move_journal"

    // models/ and embeddings/ must stay siblings: the backend looks for
    // embeddings two levels above --model_dir. loras/ and shared_blobs/ live
    // beside them so persistent LoRA assets and shared DiT weights move together
    // when switching storage locations.
    const val MODELS_DIR = "models"
    const val LORAS_DIR = "loras"
    const val SHARED_BLOBS_DIR = "shared_blobs"
    val movedDirs = listOf(MODELS_DIR, "embeddings", LORAS_DIR, SHARED_BLOBS_DIR)
    const val TEMP_DIR = "temp_downloads"

    // Suffix of a copy in progress at the destination.
    const val PARTIAL_SUFFIX = ".moving"

    // Free space kept on top of each file being copied.
    const val SPACE_MARGIN = 256L shl 20
}
