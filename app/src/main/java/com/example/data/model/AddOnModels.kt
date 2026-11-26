package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

object CustomQuestionKind {
    const val OPEN = "OPEN"
    const val FIXED = "FIXED"
}

object OpenAnswerType {
    const val SHORT_TEXT = "SHORT_TEXT"
    const val LONG_TEXT = "LONG_TEXT"
    const val NUMBER = "NUMBER"
}

object CatalogueCategory {
    const val FACILITY = "FACILITY"
    const val SERVICE = "SERVICE"
}

object CataloguePricingMode {
    const val FIXED_RATE = "FIXED_RATE"
    const val TIME_RATE = "TIME_RATE"
}

object PeriodAddOnType {
    const val LINKED_SPACE = "LINKED_SPACE"
    const val FACILITY = "FACILITY"
    const val SERVICE = "SERVICE"
}

/**
 * Provider-defined custom question configured on an EventSpaceEntity.
 * Supports Open field (Short text / Long text / Number) and Fixed field (Single or Multi-select options).
 */
data class CustomQuestionConfig(
    val id: String = UUID.randomUUID().toString(),
    val questionText: String = "",
    val kind: String = CustomQuestionKind.OPEN,
    val openAnswerType: String = OpenAnswerType.SHORT_TEXT,
    val fixedOptions: List<String> = emptyList(),
    val allowMultipleSelections: Boolean = false,
    val isRequired: Boolean = false
)

/**
 * Immutable snapshot of a provider-defined question and the customer's answer at bid submission time.
 * Stored on BidProposalEntity and ConfirmedBookingEntity so future edits never mutate historic bids.
 */
data class CustomQuestionAnswerSnapshot(
    val questionId: String = "",
    val questionText: String = "",
    val kind: String = CustomQuestionKind.OPEN,
    val openAnswerType: String = OpenAnswerType.SHORT_TEXT,
    val fixedOptions: List<String> = emptyList(),
    val allowMultipleSelections: Boolean = false,
    val isRequired: Boolean = false,
    val openAnswerText: String = "",
    val selectedOptions: List<String> = emptyList()
) {
    fun formattedAnswer(): String {
        return if (kind == CustomQuestionKind.FIXED) {
            if (selectedOptions.isEmpty()) "No option selected" else selectedOptions.joinToString(", ")
        } else {
            openAnswerText.trim().ifBlank { "No answer provided" }
        }
    }
}

/**
 * Event-space-owned Facility or Service entry managed by the Owner inside a specific Event Space.
 * Strictly isolated to its owning Event Space (never inherited by or from linked Event Spaces).
 */
@Entity(tableName = "catalogue_items")
data class CatalogueItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val spaceId: Long = 0L,
    val name: String,
    val category: String = CatalogueCategory.FACILITY, // FACILITY or SERVICE
    val description: String = "",
    val customSpecificationsJson: String = "{}", // JSON map of Spec Label -> Spec Detail
    val imageUrisJson: String = "[]", // JSON list of photo URIs
    val pricingMode: String = CataloguePricingMode.FIXED_RATE, // FIXED_RATE or TIME_RATE
    val timeRateAmount: Int = 60,
    val timeRateUnit: String = "MINUTES", // MINUTES or HOURS
    val startingPrice: Double = 50.0,
    val minAcceptablePrice: Double? = null,
    val currency: String = "USD",
    val isDisabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun allImageUris(): List<String> = AddOnJsonCodec.parseStringList(imageUrisJson)

    fun customSpecificationsMap(): Map<String, String> = AddOnJsonCodec.parseStringMap(customSpecificationsJson)

    fun calculateUnitsForDuration(bookedMinutes: Int): Int {
        if (pricingMode != CataloguePricingMode.TIME_RATE) return 1
        val unitMinutes = if (timeRateUnit.equals("HOURS", ignoreCase = true)) {
            (timeRateAmount.coerceAtLeast(1)) * 60
        } else {
            timeRateAmount.coerceAtLeast(1)
        }
        return ceil(bookedMinutes.coerceAtLeast(1).toDouble() / unitMinutes.toDouble()).toInt().coerceAtLeast(1)
    }

    fun calculateStartingPriceForDuration(bookedMinutes: Int): Double {
        return if (pricingMode == CataloguePricingMode.TIME_RATE) {
            startingPrice * calculateUnitsForDuration(bookedMinutes)
        } else {
            startingPrice
        }
    }

    fun calculateMinRequiredForDuration(bookedMinutes: Int): Double? {
        val minPrice = minAcceptablePrice ?: return null
        return if (pricingMode == CataloguePricingMode.TIME_RATE) {
            minPrice * calculateUnitsForDuration(bookedMinutes)
        } else {
            minPrice
        }
    }

    fun pricingSummaryLabel(): String {
        val formattedPrice = "$currency ${String.format(Locale.US, "%.2f", startingPrice)}"
        return if (pricingMode == CataloguePricingMode.TIME_RATE) {
            val unitLabel = if (timeRateUnit.equals("HOURS", ignoreCase = true)) {
                if (timeRateAmount == 1) "hr" else "$timeRateAmount hrs"
            } else {
                "$timeRateAmount min"
            }
            "$formattedPrice / $unitLabel"
        } else {
            "$formattedPrice fixed"
        }
    }
}

/**
 * Snapshot of an optional Additional Event Space, Facility, or Service attached to a specific
 * booking period (date + time slots) during bid creation. Read-only during negotiation & post-confirmation.
 */
data class PeriodAddOnSelection(
    val addOnType: String = PeriodAddOnType.FACILITY, // LINKED_SPACE, FACILITY, SERVICE
    val targetId: Long = 0L,
    val nameSnapshot: String = "",
    val categoryLabel: String = "Facility",
    val pricingMode: String = CataloguePricingMode.FIXED_RATE,
    val startingPriceSubtotal: Double = 0.0,
    val offerAmount: Double = 0.0,
    val minRequiredTotalSnapshot: Double? = null,
    val selectedTimeRangesLabel: String = "",
    val selectedSlotStartTimes: List<String> = emptyList(),
    val coverImageUri: String? = null
)

/**
 * Pure-JVM Moshi JSON codec for custom questions, Q&A snapshots, linked IDs, catalogue specs,
 * and per-period attached add-ons. Safe in both Android runtime and local JVM unit tests.
 */
object AddOnJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )
    private val longListAdapter = moshi.adapter<List<Long>>(
        Types.newParameterizedType(List::class.java, Long::class.javaObjectType)
    )
    private val stringMapAdapter = moshi.adapter<Map<String, String>>(
        Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
    )
    private val questionListAdapter = moshi.adapter<List<CustomQuestionConfig>>(
        Types.newParameterizedType(List::class.java, CustomQuestionConfig::class.java)
    )
    private val answerListAdapter = moshi.adapter<List<CustomQuestionAnswerSnapshot>>(
        Types.newParameterizedType(List::class.java, CustomQuestionAnswerSnapshot::class.java)
    )
    private val periodAddOnListAdapter = moshi.adapter<List<PeriodAddOnSelection>>(
        Types.newParameterizedType(List::class.java, PeriodAddOnSelection::class.java)
    )

    fun serializeStringList(items: List<String>): String = stringListAdapter.toJson(items)
    fun parseStringList(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return try {
            stringListAdapter.fromJson(json).orEmpty().filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeLongList(items: List<Long>): String = longListAdapter.toJson(items)
    fun parseLongList(json: String): List<Long> {
        if (json.isBlank()) return emptyList()
        return try {
            longListAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeStringMap(map: Map<String, String>): String = stringMapAdapter.toJson(map)
    fun parseStringMap(json: String): Map<String, String> {
        if (json.isBlank()) return emptyMap()
        return try {
            stringMapAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun serializeQuestions(items: List<CustomQuestionConfig>): String = questionListAdapter.toJson(items)
    fun parseQuestions(json: String): List<CustomQuestionConfig> {
        if (json.isBlank()) return emptyList()
        return try {
            questionListAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeQuestionAnswers(items: List<CustomQuestionAnswerSnapshot>): String = answerListAdapter.toJson(items)
    fun parseQuestionAnswers(json: String): List<CustomQuestionAnswerSnapshot> {
        if (json.isBlank()) return emptyList()
        return try {
            answerListAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializePeriodAddOns(items: List<PeriodAddOnSelection>): String = periodAddOnListAdapter.toJson(items)
    fun parsePeriodAddOns(json: String): List<PeriodAddOnSelection> {
        if (json.isBlank()) return emptyList()
        return try {
            periodAddOnListAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
