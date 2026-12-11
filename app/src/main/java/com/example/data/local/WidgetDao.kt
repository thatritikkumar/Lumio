package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WidgetDao {
    @Query("SELECT * FROM saved_widgets ORDER BY updatedAt DESC")
    fun observeSavedWidgets(): Flow<List<SavedWidgetEntity>>

    @Query("SELECT * FROM saved_widgets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): SavedWidgetEntity?

    @Query("SELECT * FROM saved_widgets ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatest(): SavedWidgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(widget: SavedWidgetEntity): Long

    @Update
    suspend fun update(widget: SavedWidgetEntity)

    @Query("DELETE FROM saved_widgets WHERE id = :id")
    suspend fun deleteById(id: Int)
}
