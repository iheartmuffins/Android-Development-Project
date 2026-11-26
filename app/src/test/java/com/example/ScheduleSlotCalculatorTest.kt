package com.example

import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.OperatingWindow
import com.example.data.model.SlotOverrideEntity
import com.example.data.schedule.ScheduleSlotCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleSlotCalculatorTest {

    private fun sampleSpace(
        windows: List<OperatingWindow> = listOf(
            OperatingWindow(startTime = "09:00", endTime = "17:00", daysOfWeek = listOf("MON", "TUE", "WED", "THU", "FRI"))
        ),
        unavailableDates: List<String> = listOf("2026-12-25"),
        slotAmount: Int = 60,
        slotUnit: String = "MINUTES"
    ): EventSpaceEntity {
        return EventSpaceEntity(
            id = 1L,
            name = "Test Venue",
            operatingWindowsJson = ScheduleSlotCalculator.serializeWindowsJson(windows),
            slotDurationAmount = slotAmount,
            slotDurationUnit = slotUnit,
            startingPricePerSlot = 100.0,
            unavailableDatesJson = ScheduleSlotCalculator.serializeStringList(unavailableDates),
            isBiddingEnabled = true,
            minAcceptableBidPerSlot = 75.0
        )
    }

    @Test
    fun `generates complete slots only and drops leftover shorter minutes`() {
        val space = sampleSpace(
            windows = listOf(OperatingWindow(startTime = "09:00", endTime = "11:30", daysOfWeek = listOf("TUE"))),
            slotAmount = 60,
            slotUnit = "MINUTES"
        )
        // 2026-11-17 is a Tuesday
        val config = ScheduleSlotCalculator.resolveEffectiveConfig(space, "2026-11-17", null)
        val slots = ScheduleSlotCalculator.generateSlotsForDay(config)

        assertEquals(2, slots.size)
        assertEquals("09:00" to "10:00", slots[0].startTime to slots[0].endTime)
        assertEquals("10:00" to "11:00", slots[1].startTime to slots[1].endTime)
    }

    @Test
    fun `unions overlapping windows and respects closed gaps`() {
        val windows = listOf(
            OperatingWindow(startTime = "07:00", endTime = "10:00", daysOfWeek = listOf("TUE")),
            OperatingWindow(startTime = "09:00", endTime = "12:00", daysOfWeek = listOf("TUE")),
            OperatingWindow(startTime = "13:00", endTime = "15:00", daysOfWeek = listOf("TUE"))
        )
        val space = sampleSpace(windows = windows, slotAmount = 1, slotUnit = "HOURS")
        val config = ScheduleSlotCalculator.resolveEffectiveConfig(space, "2026-11-17", null)
        val slots = ScheduleSlotCalculator.generateSlotsForDay(config)

        // Merged: 07:00-12:00 (5 slots) + 13:00-15:00 (2 slots) = 7 slots, with 12:00-13:00 closed
        assertEquals(7, slots.size)
        assertEquals("11:00" to "12:00", slots[4].startTime to slots[4].endTime)
        assertEquals("13:00" to "14:00", slots[5].startTime to slots[5].endTime)
    }

    @Test
    fun `unavailable date defaults to closed unless overridden open`() {
        // 2026-12-25 is a Friday
        val space = sampleSpace(unavailableDates = listOf("2026-12-25"))
        val defaultConfig = ScheduleSlotCalculator.resolveEffectiveConfig(space, "2026-12-25", null)
        assertFalse(defaultConfig.isDefaultOpen)
        assertFalse(defaultConfig.isOpen)
        assertEquals(0, ScheduleSlotCalculator.generateSlotsForDay(defaultConfig).size)

        val override = DateOverrideEntity(
            id = "1_2026-12-25",
            spaceId = 1L,
            dateIso = "2026-12-25",
            isActiveOverride = true
        )
        val overriddenConfig = ScheduleSlotCalculator.resolveEffectiveConfig(space, "2026-12-25", override)
        assertTrue(overriddenConfig.isOpen)
        assertTrue(overriddenConfig.isActiveOverridden)
        assertEquals(8, ScheduleSlotCalculator.generateSlotsForDay(overriddenConfig).size)
    }

    @Test
    fun `slot override disables individual slot without altering remaining day`() {
        val space = sampleSpace(slotAmount = 2, slotUnit = "HOURS")
        val config = ScheduleSlotCalculator.resolveEffectiveConfig(space, "2026-11-17", null)
        val slotMap = mapOf(
            "11:00" to SlotOverrideEntity(
                id = "1_2026-11-17_11:00",
                spaceId = 1L,
                dateIso = "2026-11-17",
                startTime = "11:00",
                endTime = "13:00",
                isEnabled = false
            )
        )
        val slots = ScheduleSlotCalculator.generateSlotsForDay(config, slotMap)
        assertEquals(4, slots.size)
        assertTrue(slots[0].isEnabled)
        assertFalse(slots[1].isEnabled)
        assertTrue(slots[2].isEnabled)
        assertTrue(slots[3].isEnabled)
    }
}
