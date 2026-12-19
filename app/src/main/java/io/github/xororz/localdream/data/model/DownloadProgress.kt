package io.github.xororz.localdream.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class DownloadProgress(val progress: Float, val downloadedBytes: Long, val totalBytes: Long)
