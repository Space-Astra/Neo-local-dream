package io.github.xororz.localdream.data.db

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "generation_presets",
    indices = [
        Index(value = ["favorite", "updatedAt"]),
    ],
)
data class GenerationPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String = "",
    val prompt: String = "",
    val negativePrompt: String = "",
    val steps: Int? = null,
    val cfg: Float? = null,
    val seed: Long? = null,
    val scheduler: String? = null,
    val denoiseStrength: Float? = null,
    @ColumnInfo(defaultValue = "0")
    val favorite: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)
