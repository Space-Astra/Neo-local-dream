package io.github.xororz.localdream.ui.screens.models

import io.github.xororz.localdream.data.ModelRepository
import java.io.File
import java.util.Locale

// Pure helpers backing the custom-model and custom-NPU import dialogs. Kept
// Android-free so validation, name derivation and LoRA edits stay unit-testable
// on the JVM.

/** True when [modelName] is non-blank and maps to a reserved model id. */
fun isCustomModelIdReserved(modelName: String, ignoreCase: Boolean): Boolean = modelName.isNotBlank() &&
    ModelRepository.isReservedModelId(modelName.replace(" ", ""), ignoreCase)

/** Confirm is enabled only with a non-blank name, a picked file and a free id. */
fun canConfirmCustomModelImport(
    modelName: String,
    hasSelectedFile: Boolean,
    isIdReserved: Boolean,
): Boolean = modelName.isNotBlank() && hasSelectedFile && !isIdReserved

/** Derives the pre-filled model name from a picked file's display name. */
fun deriveCustomModelName(fileName: String): String = fileName.substringBeforeLast(".")

/** NPU archives also drop a trailing `_qnn` suffix from the derived name. */
fun deriveCustomNpuModelName(fileName: String): String = deriveCustomModelName(fileName).substringBefore("_qnn")

/** Display name for a URI path segment, hiding the primary-storage prefix. */
fun cleanPickerFileName(pathSegment: String?): String = (pathSegment ?: "Unknown file").removePrefix("primary:")

/** Appends [candidate] unless an existing LoRA entry matches [sameFile]. */
fun <T> appendLoRAIfAbsent(
    files: List<T>,
    candidate: T,
    sameFile: (existing: T, candidate: T) -> Boolean,
): List<T> = if (files.none { sameFile(it, candidate) }) files + candidate else files

/** Removes the LoRA entry at [index]; out-of-range indices leave the list unchanged. */
fun <T> removeLoRAAt(files: List<T>, index: Int): List<T> = files.filterIndexed { i, _ -> i != index }

/** Replaces the weight of the LoRA entry at [index] using [withWeight]. */
fun <T> updateLoRAWeightAt(
    files: List<T>,
    index: Int,
    newWeight: Float,
    withWeight: (T, Float) -> T,
): List<T> = files.mapIndexed { i, file ->
    if (i == index) withWeight(file, newWeight) else file
}

/** Filters saved LoRA candidates to files and sorts them by name like the picker. */
fun sortLoraLibraryFiles(files: List<File>): List<File> = files
    .filter { it.isFile && it.extension.equals("safetensors", ignoreCase = true) }
    .sortedBy { it.name.lowercase(Locale.ROOT) }
