package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.DateOverrideEntity
import com.example.data.model.SlotOverrideEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {

    @Query("SELECT * FROM date_overrides")
    fun observeAllDateOverrides(): Flow<List<DateOverrideEntity>>

    @Query("SELECT * FROM date_overrides WHERE spaceId = :spaceId")
    fun observeDateOverridesForSpace(spaceId: Long): Flow<List<DateOverrideEntity>>

    @Query("SELECT * FROM date_overrides WHERE spaceId = :spaceId AND dateIso = :dateIso LIMIT 1")
    fun observeDateOverride(spaceId: Long, dateIso: String): Flow<DateOverrideEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDateOverride(override: DateOverrideEntity)

    @Query("DELETE FROM date_overrides WHERE spaceId = :spaceId AND dateIso = :dateIso")
    suspend fun deleteDateOverride(spaceId: Long, dateIso: String)

    @Query("SELECT * FROM slot_overrides")
    fun observeAllSlotOverrides(): Flow<List<SlotOverrideEntity>>

    @Query("SELECT * FROM slot_overrides WHERE spaceId = :spaceId")
    fun observeSlotOverridesForSpace(spaceId: Long): Flow<List<SlotOverrideEntity>>

    @Query("SELECT * FROM slot_overrides WHERE spaceId = :spaceId AND dateIso = :dateIso")
    fun observeSlotOverridesForDate(spaceId: Long, dateIso: String): Flow<List<SlotOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlotOverride(slotOverride: SlotOverrideEntity)

    @Query("DELETE FROM slot_overrides WHERE spaceId = :spaceId AND dateIso = :dateIso")
    suspend fun deleteSlotOverridesForDate(spaceId: Long, dateIso: String)
}
