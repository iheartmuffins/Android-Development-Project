package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Data class representing an operating time window for recurring availability.
 * For example, 08:00 to 18:00 on ["MON", "TUE", "WED", "THU", "FRI"].
 */
data class OperatingWindow(
    val id: String = UUID.randomUUID().toString(),
    val startTime: String = "09:00",
    val endTime: String = "17:00",
    val daysOfWeek: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI")
)

/**
 * Room Entity representing a physical rentable event space.
 * Persists persistent configuration, tags, operating rules, slot sizing, and payment preferences.
 */
@Entity(tableName = "event_spaces")
data class EventSpaceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val tags: List<String> = emptyList(),
    val description: String = "",
    val spaceType: String = "Indoor", // "Indoor", "Outdoor", "Hybrid"
    val capacity: Int = 50,
    val customSpecifications: Map<String, String> = emptyMap(),
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val operatingWindowsJson: String = "", // JSON list of OperatingWindow
    val slotDurationAmount: Int = 60,
    val slotDurationUnit: String = "MINUTES", // "MINUTES" or "HOURS"
    val startingPricePerSlot: Double = 50.0,
    val currency: String = "USD",
    val unavailableDatesJson: String = "[]", // JSON list of string dates
    val isBiddingEnabled: Boolean = true,
    val minAcceptableBidPerSlot: Double? = 40.0,
    val isPlatformPaymentsEnabled: Boolean = false,
    val refundCutoffDays: Int = 7,
    val paymentGateTimerMinutes: Int = 30,
    val additionalInfo: String = "",
    val coverImageUri: String? = null,
    val imageUrisJson: String = "[]", // JSON list of photo URIs (first photo acts as cover)
    val customQuestionsJson: String = "[]", // JSON list of CustomQuestionConfig
    val additionalSpacesEnabled: Boolean = false,
    val linkedAdditionalSpaceIdsJson: String = "[]", // JSON list of linked EventSpaceEntity IDs
    val facilitiesEnabled: Boolean = false,
    val linkedCatalogueItemIdsJson: String = "[]", // Legacy compatibility IDs
    val isDisabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun allImageUris(): List<String> {
        val parsed = AddOnJsonCodec.parseStringList(imageUrisJson)
        return if (parsed.isNotEmpty()) parsed else listOfNotNull(coverImageUri?.takeIf { it.isNotBlank() })
    }

    fun customQuestions(): List<CustomQuestionConfig> = AddOnJsonCodec.parseQuestions(customQuestionsJson)

    fun linkedAdditionalSpaceIds(): List<Long> = AddOnJsonCodec.parseLongList(linkedAdditionalSpaceIdsJson)

    fun linkedCatalogueItemIds(): List<Long> = AddOnJsonCodec.parseLongList(linkedCatalogueItemIdsJson)

    val hasGpsCoordinates: Boolean
        get() = latitude != null && longitude != null
}

/**
 * Room Entity storing date-specific availability, operating-window, slot-size,
 * and pricing overrides for a single calendar date (YYYY-MM-DD) of an EventSpace.
 * Null override fields inherit directly from the parent EventSpaceEntity.
 */
@Entity(tableName = "date_overrides")
data class DateOverrideEntity(
    @PrimaryKey
    val id: String, // "${spaceId}_$dateIso"
    val spaceId: Long,
    val dateIso: String, // YYYY-MM-DD
    val isActiveOverride: Boolean? = null,
    val operatingWindowsJson: String? = null,
    val slotDurationAmountOverride: Int? = null,
    val slotDurationUnitOverride: String? = null,
    val startingPriceOverride: Double? = null,
    val minAcceptableBidOverride: Double? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Room Entity storing individual per-slot ON/OFF availability overrides for a date.
 */
@Entity(tableName = "slot_overrides")
data class SlotOverrideEntity(
    @PrimaryKey
    val id: String, // "${spaceId}_${dateIso}_$startTime"
    val spaceId: Long,
    val dateIso: String, // YYYY-MM-DD
    val startTime: String, // HH:mm
    val endTime: String, // HH:mm
    val isEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

