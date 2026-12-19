package io.github.xororz.localdream.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import io.github.xororz.localdream.data.tags.CachedTagDictionary
import io.github.xororz.localdream.data.tags.TagCacheCodec
import io.github.xororz.localdream.data.tags.TagCacheMetadata
import io.github.xororz.localdream.data.tags.TagDictionaryIndex
import io.github.xororz.localdream.data.tags.TagDictionaryParser
import io.github.xororz.localdream.data.tags.TagIndexBuilder
import io.github.xororz.localdream.data.tags.TagPromptEditor
import io.github.xororz.localdream.data.tags.TagSearchEngine
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class TagAutocompleteRepository private constructor(private val context: Context) {
    private val loadMutex = Mutex()

    @Volatile
    private var loadedData: TagDictionaryIndex? = null

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val dictDir = File(context.filesDir, DICT_DIR).also { it.mkdirs() }
    private val mainFile = File(dictDir, MAIN_FILE_NAME)
    private val translationFile = File(dictDir, TRANSLATION_FILE_NAME)
    private val cacheFile = File(dictDir, CACHE_FILE_NAME)

    private val _state = MutableStateFlow(readStateFromDisk())
    val state: StateFlow<DictionaryState> = _state.asStateFlow()

    suspend fun warmUp() {
        if (!state.value.mainImported) return
        ensureLoaded()
    }

    suspend fun suggest(query: String, limit: Int = 12): List<TagSuggestion> {
        if (!state.value.mainImported) return emptyList()
        val isTranslationQuery = containsNonAsciiLetter(query)
        if (isTranslationQuery && !state.value.translationImported) return emptyList()

        val normalizedQuery = normalizeQuery(query)
        if (normalizedQuery.isEmpty()) return emptyList()

        val data = ensureLoaded() ?: return emptyList()

        return withContext(Dispatchers.Default) {
            if (isTranslationQuery) {
                TagSearchEngine.suggestByTranslation(data, normalizeTranslation(query), limit)
            } else {
                TagSearchEngine.suggestByEnglish(data, normalizedQuery, limit)
            }
        }
    }

    suspend fun importMainCsv(uri: Uri, displayName: String?): ImportResult = withContext(Dispatchers.IO) {
        runCatching {
            val lineCount = copyUriToFile(uri, mainFile) { cells ->
                TagDictionaryParser.isValidMainRow(cells)
            }
            if (lineCount == 0) {
                mainFile.delete()
                return@withContext ImportResult.Error("empty")
            }
            invalidate()
            prefs.edit {
                putString(KEY_MAIN_NAME, displayName ?: MAIN_FILE_NAME)
                putInt(KEY_MAIN_LINES, lineCount)
            }
            _state.value = readStateFromDisk()
            ImportResult.Success(lineCount)
        }.getOrElse {
            mainFile.delete()
            ImportResult.Error(it.message ?: "unknown")
        }
    }

    suspend fun importTranslationCsv(uri: Uri, displayName: String?): ImportResult = withContext(Dispatchers.IO) {
        runCatching {
            val lineCount = copyUriToFile(uri, translationFile) { cells ->
                TagDictionaryParser.isValidTranslationRow(cells)
            }
            if (lineCount == 0) {
                translationFile.delete()
                return@withContext ImportResult.Error("empty")
            }
            invalidate()
            prefs.edit {
                putString(KEY_TRANSLATION_NAME, displayName ?: TRANSLATION_FILE_NAME)
                putInt(KEY_TRANSLATION_LINES, lineCount)
            }
            _state.value = readStateFromDisk()
            ImportResult.Success(lineCount)
        }.getOrElse {
            translationFile.delete()
            ImportResult.Error(it.message ?: "unknown")
        }
    }

    fun clearMainCsv() {
        mainFile.delete()
        prefs.edit {
            remove(KEY_MAIN_NAME)
            remove(KEY_MAIN_LINES)
        }
        invalidate()
        _state.value = readStateFromDisk()
    }

    fun clearTranslationCsv() {
        translationFile.delete()
        prefs.edit {
            remove(KEY_TRANSLATION_NAME)
            remove(KEY_TRANSLATION_LINES)
        }
        invalidate()
        _state.value = readStateFromDisk()
    }

    private fun invalidate() {
        loadedData = null
        if (cacheFile.exists()) cacheFile.delete()
    }

    private fun readStateFromDisk(): DictionaryState {
        val mainImported = mainFile.exists() && mainFile.length() > 0
        val translationImported = translationFile.exists() && translationFile.length() > 0
        return DictionaryState(
            mainImported = mainImported,
            mainFileName = if (mainImported) prefs.getString(KEY_MAIN_NAME, null) else null,
            mainEntryCount = if (mainImported) prefs.getInt(KEY_MAIN_LINES, 0) else 0,
            translationImported = translationImported,
            translationFileName = if (translationImported) {
                prefs.getString(
                    KEY_TRANSLATION_NAME,
                    null,
                )
            } else {
                null
            },
            translationEntryCount = if (translationImported) {
                prefs.getInt(
                    KEY_TRANSLATION_LINES,
                    0,
                )
            } else {
                0
            },
        )
    }

    private suspend fun ensureLoaded(): TagDictionaryIndex? {
        loadedData?.let { return it }

        return loadMutex.withLock {
            loadedData?.let { return@withLock it }
            val loaded = withContext(Dispatchers.IO) { loadData() }
            loadedData = loaded
            loaded
        }
    }

    private fun loadData(): TagDictionaryIndex? {
        if (!mainFile.exists()) return null
        val cached = loadEntriesFromCache()
        val entries: List<TagEntry>
        val englishBitmaps: LongArray
        if (cached != null) {
            entries = cached.entries
            englishBitmaps = cached.englishBitmaps
        } else {
            val parsed = parseCsvEntries() ?: return null
            englishBitmaps = TagIndexBuilder.computeEnglishBitmaps(parsed)
            saveEntriesToCache(parsed, englishBitmaps)
            entries = parsed
        }
        return TagIndexBuilder.build(entries, englishBitmaps)
    }

    private fun parseCsvEntries(): List<TagEntry>? {
        if (!mainFile.exists()) return null
        val translationMap = if (translationFile.exists()) loadTranslationMap() else emptyMap()
        val estimated = prefs.getInt(KEY_MAIN_LINES, 0).coerceAtLeast(16)
        return mainFile.inputStream().use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).useLines { lines ->
                TagDictionaryParser.parseEntries(lines, translationMap, estimated)
            }
        }
    }

    private fun loadTranslationMap(): Map<String, String> {
        val estimated = prefs.getInt(KEY_TRANSLATION_LINES, 0).coerceAtLeast(16)
        return translationFile.inputStream().use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).useLines { lines ->
                TagDictionaryParser.parseTranslationMap(lines, estimated)
            }
        }
    }

    private fun cacheMetadata(): TagCacheMetadata = TagCacheMetadata(
        mainSize = mainFile.length(),
        mainLastModified = mainFile.lastModified(),
        translationSize = if (translationFile.exists()) translationFile.length() else 0L,
        translationLastModified = if (translationFile.exists()) translationFile.lastModified() else 0L,
    )

    private fun loadEntriesFromCache(): CachedTagDictionary? {
        if (!cacheFile.exists()) return null
        return runCatching {
            DataInputStream(BufferedInputStream(cacheFile.inputStream())).use { input ->
                TagCacheCodec.read(input, cacheMetadata())
            }
        }.getOrElse {
            cacheFile.delete()
            null
        }
    }

    private fun saveEntriesToCache(entries: List<TagEntry>, englishBitmaps: LongArray) {
        runCatching {
            DataOutputStream(BufferedOutputStream(cacheFile.outputStream())).use { output ->
                TagCacheCodec.write(output, cacheMetadata(), entries, englishBitmaps)
            }
        }.onFailure {
            cacheFile.delete()
        }
    }

    private fun copyUriToFile(uri: Uri, target: File, isValidRow: (List<String>) -> Boolean): Int {
        val input: InputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("cannot open uri")
        var validRows = 0
        input.use { stream ->
            target.outputStream().use { out ->
                val reader = BufferedReader(InputStreamReader(stream))
                val writer = out.bufferedWriter()
                reader.forEachLine { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty()) return@forEachLine
                    val cells = parseCsvLine(line)
                    if (!isValidRow(cells)) return@forEachLine
                    writer.write(rawLine)
                    writer.newLine()
                    validRows++
                }
                writer.flush()
            }
        }
        return validRows
    }

    companion object {
        private const val PREFS_NAME = "tag_autocomplete_prefs"
        private const val DICT_DIR = "tagcomplete"
        private const val MAIN_FILE_NAME = "main.csv"
        private const val TRANSLATION_FILE_NAME = "translation.csv"
        private const val CACHE_FILE_NAME = "dict.bin"
        private const val KEY_MAIN_NAME = "main_csv_name"
        private const val KEY_MAIN_LINES = "main_csv_lines"
        private const val KEY_TRANSLATION_NAME = "translation_csv_name"
        private const val KEY_TRANSLATION_LINES = "translation_csv_lines"

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: TagAutocompleteRepository? = null

        fun getInstance(context: Context): TagAutocompleteRepository = instance ?: synchronized(this) {
            instance ?: TagAutocompleteRepository(context.applicationContext).also {
                instance = it
            }
        }

        fun extractActiveTag(text: String, selection: Int): ActiveTagContext? = TagPromptEditor.extractActiveTag(text, selection)

        fun applySuggestion(text: String, selection: Int, suggestion: TagSuggestion): Pair<String, Int> = TagPromptEditor.applySuggestion(text, selection, suggestion)

        fun adjustActiveTagWeight(text: String, selection: Int, delta: Double): Pair<String, Int>? = TagPromptEditor.adjustActiveTagWeight(text, selection, delta)

        fun clearActiveTag(text: String, selection: Int): Pair<String, Int>? = TagPromptEditor.clearActiveTag(text, selection)

        fun appendTagAfterActive(text: String, selection: Int): Pair<String, Int>? = TagPromptEditor.appendTagAfterActive(text, selection)
    }
}
