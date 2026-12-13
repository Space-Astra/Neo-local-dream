package io.github.xororz.localdream.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GenerationPresetDao {
    @Query("SELECT * FROM generation_presets ORDER BY favorite DESC, updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<GenerationPresetEntity>>

    @Query("SELECT * FROM generation_presets ORDER BY favorite DESC, updatedAt DESC, id DESC")
    suspend fun getAllOnce(): List<GenerationPresetEntity>

    @Query("SELECT * FROM generation_presets WHERE id = :id")
    suspend fun getById(id: Long): GenerationPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: GenerationPresetEntity): Long

    @Query("UPDATE generation_presets SET favorite = :favorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long): Int

    @Query("DELETE FROM generation_presets WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT COUNT(*) FROM generation_presets")
    fun observeCount(): Flow<Int>
}
