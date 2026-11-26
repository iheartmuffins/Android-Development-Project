package com.example.data.repository

import com.example.data.local.ScheduleDao
import com.example.data.model.DateOverrideEntity
import com.example.data.model.SlotOverrideEntity
import kotlinx.coroutines.flow.Flow

class ScheduleRepository(private val scheduleDao: ScheduleDao) {

    fun observeAllDateOverrides(): Flow<List<DateOverrideEntity>> =
        scheduleDao.observeAllDateOverrides()

    fun observeAllSlotOverrides(): Flow<List<SlotOverrideEntity>> =
        scheduleDao.observeAllSlotOverrides()

    fun observeDateOverrides(spaceId: Long): Flow<List<DateOverrideEntity>> =
        scheduleDao.observeDateOverridesForSpace(spaceId)

    fun observeSlotOverrides(spaceId: Long): Flow<List<SlotOverrideEntity>> =
        scheduleDao.observeSlotOverridesForSpace(spaceId)

    suspend fun saveDateOverride(override: DateOverrideEntity) {
        scheduleDao.upsertDateOverride(override)
    }

    suspend fun resetDateOverride(spaceId: Long, dateIso: String) {
        scheduleDao.deleteDateOverride(spaceId, dateIso)
        scheduleDao.deleteSlotOverridesForDate(spaceId, dateIso)
    }

    suspend fun setSlotEnabled(
        spaceId: Long,
        dateIso: String,
        startTime: String,
        endTime: String,
        isEnabled: Boolean
    ) {
        val entity = SlotOverrideEntity(
            id = "${spaceId}_${dateIso}_$startTime",
            spaceId = spaceId,
            dateIso = dateIso,
            startTime = startTime,
            endTime = endTime,
            isEnabled = isEnabled
        )
        scheduleDao.upsertSlotOverride(entity)
    }
}
