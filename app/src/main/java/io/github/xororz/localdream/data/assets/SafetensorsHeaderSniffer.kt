package io.github.xororz.localdream.data.assets

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class EmbeddingArch {
    SD15,
    SDXL,
    UNKNOWN,
}

/**
 * Lightweight `.safetensors` header inspector that reads only the JSON header
 * (capped at 2 MiB) to infer whether a textual-inversion embedding targets
 * SD 1.5 (768-dim) or SDXL (clip_l + clip_g / 1280+ dim) without touching
 * tensor weights.
 */
object SafetensorsHeaderSniffer {
    private const val MAX_HEADER_BYTES = 2 * 1024 * 1024
    private val SHAPE_PATTERN = Regex(""""shape"\s*:\s*\[([^\]]*)\]""")

    fun sniffEmbeddingArch(file: File): EmbeddingArch {
        if (!file.isFile || file.length() < 10L) return EmbeddingArch.UNKNOWN
        val headerJson = readHeaderJson(file) ?: return EmbeddingArch.UNKNOWN
        return classifyEmbeddingHeader(headerJson)
    }

    internal fun readHeaderJson(file: File): String? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val lenBuf = ByteArray(8)
            if (raf.read(lenBuf) != 8) return null
            val headerLen = ByteBuffer.wrap(lenBuf).order(ByteOrder.LITTLE_ENDIAN).long
            if (headerLen <= 2L || headerLen > MAX_HEADER_BYTES || headerLen > file.length() - 8L) {
                return null
            }
            val headerBytes = ByteArray(headerLen.toInt())
            raf.readFully(headerBytes)
            String(headerBytes, Charsets.UTF_8)
        }
    }.getOrNull()

    internal fun classifyEmbeddingHeader(headerJson: String): EmbeddingArch {
        val hasClipL = headerJson.contains("\"clip_l\"")
        val hasClipG = headerJson.contains("\"clip_g\"")
        if (hasClipL && hasClipG) return EmbeddingArch.SDXL

        val lastDims = SHAPE_PATTERN.findAll(headerJson).mapNotNull { match ->
            match.groupValues[1]
                .split(',')
                .mapNotNull { it.trim().toIntOrNull() }
                .lastOrNull()
        }.toSet()

        return when {
            1280 in lastDims || 2048 in lastDims -> EmbeddingArch.SDXL
            768 in lastDims -> EmbeddingArch.SD15
            else -> EmbeddingArch.UNKNOWN
        }
    }
}
