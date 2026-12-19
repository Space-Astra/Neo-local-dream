package io.github.xororz.localdream.data.storage.shared

import io.github.xororz.localdream.data.catalog.ModelCatalogParser
import io.github.xororz.localdream.data.storage.LinkMode
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON manifest codec and file persistence for `shared_index.json`.
 * The index file is written via a sibling `.tmp` file and moved/copied into place.
 */
internal object SharedComponentIndexCodec {
    const val FILE_NAME = "shared_index.json"

    fun decode(rawJson: String): LinkedHashMap<String, SharedBlobRecord> {
        val root = JSONObject(rawJson)
        val map = linkedMapOf<String, SharedBlobRecord>()
        val arr = root.optJSONArray("blobs") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val key = obj.optString("sharedKey", "").trim()
            val fileName = obj.optString("fileName", "").trim()
            if (!ModelCatalogParser.isValidSharedKey(key) || !ModelCatalogParser.isValidLocalFileName(fileName)) {
                continue
            }
            val refs = mutableSetOf<String>()
            val refsArr = obj.optJSONArray("refModelIds") ?: JSONArray()
            for (r in 0 until refsArr.length()) {
                val id = refsArr.optString(r, "").trim()
                if (id.isNotEmpty()) refs += id
            }
            val modes = mutableMapOf<String, LinkMode>()
            val modesObj = obj.optJSONObject("linkModes")
            if (modesObj != null) {
                val keys = modesObj.keys()
                while (keys.hasNext()) {
                    val mId = keys.next()
                    val rawMode = modesObj.optString(mId, "")
                    LinkMode.entries.firstOrNull { it.name == rawMode }?.let { modes[mId] = it }
                }
            }
            val sha = obj.optString("sha256", "").trim().takeIf { it.isNotEmpty() }
            map[key] = SharedBlobRecord(
                sharedKey = key,
                fileName = fileName,
                sizeBytes = obj.optLong("sizeBytes", 0L),
                sourceRemote = obj.optString("sourceRemote", ""),
                sha256 = sha,
                refModelIds = refs,
                linkModes = modes,
            )
        }
        return map
    }

    fun encode(index: Map<String, SharedBlobRecord>, version: Int): String {
        val arr = JSONArray()
        for (record in index.values) {
            val obj = JSONObject()
            obj.put("sharedKey", record.sharedKey)
            obj.put("fileName", record.fileName)
            obj.put("sizeBytes", record.sizeBytes)
            obj.put("sourceRemote", record.sourceRemote)
            if (!record.sha256.isNullOrBlank()) {
                obj.put("sha256", record.sha256)
            }
            val refsArr = JSONArray()
            record.refModelIds.sorted().forEach { refsArr.put(it) }
            obj.put("refModelIds", refsArr)

            val modesObj = JSONObject()
            record.linkModes.forEach { (id, mode) -> modesObj.put(id, mode.name) }
            obj.put("linkModes", modesObj)
            arr.put(obj)
        }
        val root = JSONObject()
        root.put("version", version)
        root.put("blobs", arr)
        return root.toString(2)
    }

    fun readOrEmpty(indexFile: File): MutableMap<String, SharedBlobRecord> {
        if (!indexFile.isFile || indexFile.length() <= 0L) return linkedMapOf()
        return runCatching { decode(indexFile.readText(Charsets.UTF_8)) }
            .getOrElse { linkedMapOf<String, SharedBlobRecord>() }
    }

    fun write(rootDir: File, index: Map<String, SharedBlobRecord>, version: Int) {
        val dir = rootDir.apply { mkdirs() }
        val tmp = File(dir, "$FILE_NAME.tmp")
        val target = File(dir, FILE_NAME)
        tmp.writeText(encode(index, version), Charsets.UTF_8)
        if (target.exists()) target.delete()
        SharedComponentFileOps.moveReplacing(tmp, target)
    }
}
