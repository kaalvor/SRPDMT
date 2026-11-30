package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameProfileDao {
    @Query("SELECT * FROM game_profiles ORDER BY isPinned DESC, lastPlayedAt DESC, name ASC")
    fun observeAllProfiles(): Flow<List<GameProfileEntity>>

    @Query("SELECT COUNT(*) FROM game_profiles")
    suspend fun getProfileCount(): Int

    @Query("SELECT * FROM game_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): GameProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: GameProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(profiles: List<GameProfileEntity>)

    @Update
    suspend fun updateProfile(profile: GameProfileEntity)

    @Query("DELETE FROM game_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ControlLayoutDao {
    @Query("SELECT * FROM control_layouts ORDER BY isActive DESC, id ASC")
    fun observeAllLayouts(): Flow<List<ControlLayoutEntity>>

    @Query("SELECT COUNT(*) FROM control_layouts")
    suspend fun getLayoutCount(): Int

    @Query("SELECT * FROM control_layouts WHERE id = :id LIMIT 1")
    suspend fun getLayoutById(id: Long): ControlLayoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLayout(layout: ControlLayoutEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(layouts: List<ControlLayoutEntity>)

    @Update
    suspend fun updateLayout(layout: ControlLayoutEntity)

    @Query("UPDATE control_layouts SET isActive = (id = :activeId)")
    suspend fun setActiveLayout(activeId: Long)

    @Query("DELETE FROM control_layouts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
