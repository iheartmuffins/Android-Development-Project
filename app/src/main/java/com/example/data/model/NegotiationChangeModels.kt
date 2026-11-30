package com.example.data.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object PeriodAddOnChangeType {
    const val ALTER = "ALTER"
    const val REMOVE = "REMOVE"
    const val ADD = "ADD"
}

/**
 * Granular pending alteration, removal, or addition proposed for a specific add-on
 * (Additional Event Space, Facility, or Service) on a booking period during negotiation.
 */
data class PendingAddOnAlteration(
    val addOnKey: String = "",
    val addOnType: String = PeriodAddOnType.LINKED_SPACE,
    val targetId: Long = 0L,
    val nameSnapshot: String = "",
    val categoryLabel: String = "",
    val changeType: String = PeriodAddOnChangeType.ALTER,
    val proposedOfferAmount: Double? = null,
    val proposedStartingPriceSubtotal: Double = 0.0,
    val proposedSlotStartTimes: List<String> = emptyList(),
    val proposedTimeRangesLabel: String = ""
)

/**
 * Read-only notice recorded when an attached add-on was directly removed (e.g., by Customer)
 * so the counterparty sees a clear informational "Removed" card without Accept/Reject buttons.
 */
data class RemovedAddOnNotice(
    val addOnKey: String = "",
    val nameSnapshot: String = "",
    val removedByActor: String = NegotiationActor.CUSTOMER,
    val removedAtVersion: Int = 1
)

enum class NegotiationChangeItemKind {
    SCHEDULE,
    MAIN_PRICE,
    ADD_ON_TIME,
    ADD_ON_PRICE,
    ADD_ON_REMOVE,
    ADD_ON_ADD,
    PERIOD_REMOVE
}

/**
 * UI & domain representation of a single granular "From -> To" change card or read-only removal notice
 * inside a booking period during negotiation.
 */
data class NegotiationChangeItem(
    val itemKey: String,
    val kind: NegotiationChangeItemKind,
    val title: String,
    val changeLines: List<String>,
    val requiresDecision: Boolean,
    val addOnKey: String? = null
)

object NegotiationChangeKeys {
    const val SCHEDULE = "SCHEDULE"
    const val MAIN_PRICE = "PRICE"
    const val PERIOD_REMOVE = "PERIOD_REMOVE"

    fun forAddOn(addOnType: String, targetId: Long): String = "ADDON_${addOnType}_${targetId}"
    fun forAddOnTime(addOnType: String, targetId: Long): String = "ADDON_TIME_${addOnType}_${targetId}"
    fun forAddOnPrice(addOnType: String, targetId: Long): String = "ADDON_PRICE_${addOnType}_${targetId}"
    fun forAddOnRemove(addOnType: String, targetId: Long): String = "ADDON_REMOVE_${addOnType}_${targetId}"
    fun forAddOnAdd(addOnType: String, targetId: Long): String = "ADDON_ADD_${addOnType}_${targetId}"
    fun addOnIdentityKey(addOnType: String, targetId: Long): String = "${addOnType}_${targetId}"
}

object NegotiationChangeJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val pendingAddOnListType = Types.newParameterizedType(
        List::class.java,
        PendingAddOnAlteration::class.java
    )
    private val pendingAddOnAdapter = moshi.adapter<List<PendingAddOnAlteration>>(pendingAddOnListType)

    private val removedNoticeListType = Types.newParameterizedType(
        List::class.java,
        RemovedAddOnNotice::class.java
    )
    private val removedNoticeAdapter = moshi.adapter<List<RemovedAddOnNotice>>(removedNoticeListType)

    fun serializePendingAddOnChanges(items: List<PendingAddOnAlteration>): String {
        return try {
            pendingAddOnAdapter.toJson(items)
        } catch (_: Exception) {
            "[]"
        }
    }

    fun parsePendingAddOnChanges(json: String?): List<PendingAddOnAlteration> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            pendingAddOnAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeRemovedAddOnNotices(items: List<RemovedAddOnNotice>): String {
        return try {
            removedNoticeAdapter.toJson(items)
        } catch (_: Exception) {
            "[]"
        }
    }

    fun parseRemovedAddOnNotices(json: String?): List<RemovedAddOnNotice> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            removedNoticeAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
