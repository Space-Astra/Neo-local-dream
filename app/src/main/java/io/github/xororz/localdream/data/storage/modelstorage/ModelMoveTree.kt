package io.github.xororz.localdream.data.storage.modelstorage

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

internal interface MoveJournalHandle {
    fun record(a: File, b: File)
    fun names(a: File, b: File): Boolean
    fun clear()
}

internal fun journalMatches(lines: Set<String>?, a: File, b: File): Boolean = lines == setOf(a.absolutePath, b.absolutePath)

/**
 * Names the one file whose copy is committed at the destination while its
 * source may still exist: the only file found on both sides after an
 * interruption that is safe to treat as moved. Holds both paths, so it
 * also matches when the move is turned around.
 */
internal class ModelMoveJournal(private val file: File) : MoveJournalHandle {
    override fun record(a: File, b: File) {
        FileOutputStream(file).use { out ->
            out.write("${a.absolutePath}\n${b.absolutePath}".toByteArray())
            out.fd.sync()
        }
    }

    override fun names(a: File, b: File): Boolean = journalMatches(runCatching { file.readLines().toSet() }.getOrNull(), a, b)

    override fun clear() {
        file.delete()
    }
}

/**
 * Moves [src] to [dst] one file at a time. A file already at the
 * destination stops the move, except the one [journal] names: its copy was
 * committed, and the app died before its source was deleted.
 */
internal object ModelMoveTree {
    fun move(
        src: File,
        dst: File,
        journal: MoveJournalHandle,
        rename: (File, File) -> Boolean = { from, to -> from.renameTo(to) },
        onBytes: (Long) -> Unit,
    ) {
        if (src.isDirectory) {
            if (!dst.isDirectory && !dst.mkdirs()) throw IOException("cannot create ${dst.path}")
            val children = src.listFiles() ?: throw IOException("cannot read ${src.path}")
            for (child in children) {
                move(child, File(dst, child.name), journal, rename, onBytes)
            }
            if (!src.delete()) throw IOException("cannot delete ${src.path}")
            return
        }
        if (src.name.endsWith(ModelStorageLayout.PARTIAL_SUFFIX)) {
            // A partial copy left by a move the other way.
            src.delete()
            return
        }
        val len = src.length()
        if (dst.exists()) {
            if (!journal.names(src, dst) || dst.length() != len) {
                throw IOException("${dst.path} already exists")
            }
            deleteOrThrow(src)
            journal.clear()
            onBytes(len)
            return
        }
        if (rename(src, dst)) {
            onBytes(len)
            return
        }

        // Internal and shared storage are different mounts, so this is the
        // usual path: copy under a temporary name, then rename, so a
        // half-copied file never appears under its real name.
        val tmp = File(dst.parentFile, dst.name + ModelStorageLayout.PARTIAL_SUFFIX)
        // Left by an interrupted copy; it would count against the space below.
        tmp.delete()
        val free = generateSequence(dst) { it.parentFile }.first { it.exists() }.usableSpace
        if (free < len + ModelStorageLayout.SPACE_MARGIN) {
            throw IOException("not enough space for ${src.name}: needs ${len shr 20} MB, ${free shr 20} MB free")
        }
        try {
            src.inputStream().use { input ->
                FileOutputStream(tmp).use { output ->
                    val buffer = ByteArray(1 shl 20)
                    var since = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        since += n
                        if (since >= 64L shl 20) {
                            onBytes(since)
                            since = 0
                        }
                    }
                    onBytes(since)
                    // On disk before the source, the only other copy, is deleted.
                    output.fd.sync()
                }
            }
            if (tmp.length() != len) throw IOException("could not copy ${src.name}")
            journal.record(src, dst)
            if (!tmp.renameTo(dst)) throw IOException("could not move ${src.name}")
        } finally {
            // Gone after a successful rename; otherwise a partial copy.
            tmp.delete()
        }
        deleteOrThrow(src)
        journal.clear()
    }

    private fun deleteOrThrow(file: File) {
        if (!file.delete()) throw IOException("cannot delete ${file.path}")
    }
}
