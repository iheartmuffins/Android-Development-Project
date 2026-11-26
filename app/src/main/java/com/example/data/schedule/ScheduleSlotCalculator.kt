package com.example.data.schedule

import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.OperatingWindow
import com.example.data.model.SlotOverrideEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class SlotBidStatus(val label: String) {
    NO_BIDS("No bids"),
    PENDING_BIDS("Pending bids"),
    ACCEPTED_AWAITING_PAYMENT("Accepted — Awaiting payment"),
    ACCEPTED_AWAITING_AGREEMENT("Accepted — Awaiting agreement"),
    ACCEPTED_RESERVED("Accepted — Reserved")
}

data class EffectiveDayConfig(
    val dateIso: String,
    val weekdayCode: String,
    val isDefaultOpen: Boolean,
    val isOpen: Boolean,
    val operatingWindows: List<OperatingWindow>,
    val slotDurationAmount: Int,
    val slotDurationUnit: String,
    val startingPricePerSlot: Double,
    val minAcceptableBidPerSlot: Double?,
    val isActiveOverridden: Boolean,
    val isWindowsOverridden: Boolean,
    val isSlotDurationOverridden: Boolean,
    val isPriceOverridden: Boolean,
    val isMinBidOverridden: Boolean
) {
    val hasAnyOverride: Boolean
        get() = isActiveOverridden ||
            isWindowsOverridden ||
            isSlotDurationOverridden ||
            isPriceOverridden ||
            isMinBidOverridden
}

data class GeneratedSlotItem(
    val startTime: String,
    val endTime: String,
    val isEnabled: Boolean,
    val bidStatus: SlotBidStatus = SlotBidStatus.NO_BIDS,
    val bidCount: Int = 0,
    val canToggleOff: Boolean = true,
    val toggleBlockReason: String? = null,
    val hasAcceptedBid: Boolean = false
)

data class DaySummaryCardModel(
    val dateIso: String,
    val monthKey: String,
    val monthLabel: String,
    val weekdayShort: String,
    val dayNumber: String,
    val dateShortLabel: String,
    val isOpen: Boolean,
    val hoursSummary: String,
    val totalSlots: Int,
    val availableSlots: Int,
    val reservedSlots: Int,
    val pendingHeldSlots: Int,
    val pendingBidCount: Int,
    val slotsWithPendingBids: Int,
    val hasOverrides: Boolean
)

/**
 * Pure schedule calculator implementing VenueOps date-override precedence,
 * interval unioning across multiple operating windows, and complete-slot slicing.
 */
object ScheduleSlotCalculator {

    private val isoFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }

    private val weekdayShortFormat: SimpleDateFormat
        get() = SimpleDateFormat("EEE", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private val fullDateFormat: SimpleDateFormat
        get() = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private val shortDateFormat: SimpleDateFormat
        get() = SimpleDateFormat("dd MMM", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private val monthKeyFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private val monthLabelFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    fun todayUtcIso(): String {
        val localCal = Calendar.getInstance()
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH)
            )
        }
        return isoFormat.format(utcCal.time)
    }

    fun addDaysIso(startIso: String, days: Int): String {
        val cal = parseIsoToUtcCalendar(startIso) ?: return startIso
        cal.add(Calendar.DAY_OF_MONTH, days)
        return isoFormat.format(cal.time)
    }

    fun enumerateDateRange(fromIso: String, toIso: String, maxDays: Int = 366): List<String> {
        if (fromIso > toIso) return emptyList()
        val current = parseIsoToUtcCalendar(fromIso) ?: return emptyList()
        val end = parseIsoToUtcCalendar(toIso) ?: return emptyList()
        val result = mutableListOf<String>()
        var count = 0
        while (!current.after(end) && count < maxDays) {
            result.add(isoFormat.format(current.time))
            current.add(Calendar.DAY_OF_MONTH, 1)
            count++
        }
        return result
    }

    fun monthBoundsForOffset(monthOffset: Int): Pair<String, String> {
        val localCal = Calendar.getInstance()
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(localCal.get(Calendar.YEAR), localCal.get(Calendar.MONTH), 1)
            add(Calendar.MONTH, monthOffset)
        }
        val first = isoFormat.format(utcCal.time)
        utcCal.set(Calendar.DAY_OF_MONTH, utcCal.getActualMaximum(Calendar.DAY_OF_MONTH))
        val last = isoFormat.format(utcCal.time)
        return first to last
    }

    fun fullYearBounds(): Pair<String, String> {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        return "$year-01-01" to "$year-12-31"
    }

    fun formatFullDateDisplay(dateIso: String): String {
        val cal = parseIsoToUtcCalendar(dateIso) ?: return dateIso
        return fullDateFormat.format(cal.time)
    }

    fun weekdayCodeForIso(dateIso: String): String {
        val cal = parseIsoToUtcCalendar(dateIso) ?: return "MON"
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "MON"
            Calendar.TUESDAY -> "TUE"
            Calendar.WEDNESDAY -> "WED"
            Calendar.THURSDAY -> "THU"
            Calendar.FRIDAY -> "FRI"
            Calendar.SATURDAY -> "SAT"
            Calendar.SUNDAY -> "SUN"
            else -> "MON"
        }
    }

    fun resolveEffectiveConfig(
        space: EventSpaceEntity,
        dateIso: String,
        override: DateOverrideEntity?
    ): EffectiveDayConfig {
        val weekday = weekdayCodeForIso(dateIso)
        val unavailableDates = parseStringArray(space.unavailableDatesJson)
        val spaceWindowsForDay = parseWindowsJson(space.operatingWindowsJson)
            .filter { it.daysOfWeek.contains(weekday) }

        val isDefaultOpen = !unavailableDates.contains(dateIso) && spaceWindowsForDay.isNotEmpty()
        val effectiveOpen = override?.isActiveOverride ?: isDefaultOpen

        val isWindowsOverridden = override?.operatingWindowsJson != null
        val effectiveWindows = if (isWindowsOverridden) {
            parseWindowsJson(override!!.operatingWindowsJson!!)
        } else {
            spaceWindowsForDay
        }

        val isSlotDurationOverridden =
            override?.slotDurationAmountOverride != null && override.slotDurationUnitOverride != null
        val effectiveDurationAmount = override?.slotDurationAmountOverride ?: space.slotDurationAmount
        val effectiveDurationUnit = override?.slotDurationUnitOverride ?: space.slotDurationUnit

        val isPriceOverridden = override?.startingPriceOverride != null
        val effectivePrice = override?.startingPriceOverride ?: space.startingPricePerSlot

        val isMinBidOverridden = override?.minAcceptableBidOverride != null
        val effectiveMinBid = if (space.isBiddingEnabled) {
            override?.minAcceptableBidOverride ?: space.minAcceptableBidPerSlot
        } else {
            null
        }

        return EffectiveDayConfig(
            dateIso = dateIso,
            weekdayCode = weekday,
            isDefaultOpen = isDefaultOpen,
            isOpen = effectiveOpen,
            operatingWindows = effectiveWindows,
            slotDurationAmount = effectiveDurationAmount,
            slotDurationUnit = effectiveDurationUnit,
            startingPricePerSlot = effectivePrice,
            minAcceptableBidPerSlot = effectiveMinBid,
            isActiveOverridden = override?.isActiveOverride != null,
            isWindowsOverridden = isWindowsOverridden,
            isSlotDurationOverridden = isSlotDurationOverridden,
            isPriceOverridden = isPriceOverridden,
            isMinBidOverridden = isMinBidOverridden
        )
    }

    /**
     * Generates chronological complete slots for an effective day configuration.
     * Overlapping operating windows are merged into unified open intervals first;
     * leftover minutes shorter than one slot remain unbookable.
     */
    fun generateSlotsForDay(
        config: EffectiveDayConfig,
        slotOverrides: Map<String, SlotOverrideEntity> = emptyMap(),
        slotProposalsByStartTime: Map<String, List<BidProposalWithPeriods>> = emptyMap()
    ): List<GeneratedSlotItem> {
        if (!config.isOpen) return emptyList()

        val slotMinutes = if (config.slotDurationUnit == "HOURS") {
            config.slotDurationAmount * 60
        } else {
            config.slotDurationAmount
        }
        if (slotMinutes <= 0 || slotMinutes > 1440) return emptyList()

        val mergedIntervals = mergeOperatingWindows(config.operatingWindows)
        if (mergedIntervals.isEmpty()) return emptyList()

        val slots = mutableListOf<GeneratedSlotItem>()
        for ((intervalStart, intervalEnd) in mergedIntervals) {
            var cursor = intervalStart
            while (cursor + slotMinutes <= intervalEnd) {
                val startStr = formatMinutes(cursor)
                val endStr = formatMinutes(cursor + slotMinutes)
                val override = slotOverrides[startStr]
                val proposals = slotProposalsByStartTime[startStr].orEmpty()

                val hasReserved = proposals.any {
                    it.proposal.status == BidProposalStatus.RESERVED ||
                        it.proposal.status == BidProposalStatus.PAID
                }
                val hasAwaitingPayment = proposals.any { it.proposal.status == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT }
                val hasAwaitingAgreement = proposals.any { it.proposal.status == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT }
                val hasTermsAgreed = proposals.any { it.proposal.status == BidProposalStatus.TERMS_AGREED }
                val pendingCount = proposals.count { BidProposalStatus.isActiveNegotiation(it.proposal.status) }

                val bidStatus = when {
                    hasReserved -> SlotBidStatus.ACCEPTED_RESERVED
                    hasAwaitingPayment -> SlotBidStatus.ACCEPTED_AWAITING_PAYMENT
                    hasAwaitingAgreement -> SlotBidStatus.ACCEPTED_AWAITING_AGREEMENT
                    pendingCount > 0 -> SlotBidStatus.PENDING_BIDS
                    else -> SlotBidStatus.NO_BIDS
                }
                val canToggleOff = !hasReserved && !hasAwaitingPayment && !hasAwaitingAgreement
                val hasAcceptedBid = hasReserved || hasAwaitingPayment || hasAwaitingAgreement || hasTermsAgreed
                val toggleBlockReason = when {
                    hasReserved -> "This slot has a confirmed reservation."
                    hasAwaitingPayment -> "This slot is held while awaiting customer payment."
                    hasAwaitingAgreement -> "This slot is held while awaiting customer agreement."
                    else -> null
                }

                slots.add(
                    GeneratedSlotItem(
                        startTime = startStr,
                        endTime = endStr,
                        isEnabled = override?.isEnabled ?: true,
                        bidStatus = bidStatus,
                        bidCount = proposals.size,
                        canToggleOff = canToggleOff,
                        toggleBlockReason = toggleBlockReason,
                        hasAcceptedBid = hasAcceptedBid
                    )
                )
                cursor += slotMinutes
            }
        }
        return slots
    }

    fun buildDaySummary(
        space: EventSpaceEntity,
        dateIso: String,
        dateOverride: DateOverrideEntity?,
        slotOverridesForDate: Map<String, SlotOverrideEntity>,
        slotProposalsByStartTime: Map<String, List<BidProposalWithPeriods>> = emptyMap()
    ): DaySummaryCardModel {
        val config = resolveEffectiveConfig(space, dateIso, dateOverride)
        val slots = generateSlotsForDay(config, slotOverridesForDate, slotProposalsByStartTime)
        val availableCount = slots.count {
            it.isEnabled && (it.bidStatus == SlotBidStatus.NO_BIDS || it.bidStatus == SlotBidStatus.PENDING_BIDS)
        }
        val reservedCount = slots.count { it.bidStatus == SlotBidStatus.ACCEPTED_RESERVED }
        val heldCount = slots.count {
            it.bidStatus == SlotBidStatus.ACCEPTED_AWAITING_PAYMENT ||
                it.bidStatus == SlotBidStatus.ACCEPTED_AWAITING_AGREEMENT
        }
        val distinctPendingProposalIds = slotProposalsByStartTime.values
            .flatten()
            .filter { BidProposalStatus.isActiveNegotiation(it.proposal.status) }
            .map { it.proposal.id }
            .toSet()
        val pendingBidCount = distinctPendingProposalIds.size
        val slotsWithPendingBids = slots.count { it.bidStatus == SlotBidStatus.PENDING_BIDS && it.bidCount > 0 }

        val cal = parseIsoToUtcCalendar(dateIso)
        val weekdayShort = cal?.let { weekdayShortFormat.format(it.time) } ?: config.weekdayCode
        val dayNumber = cal?.get(Calendar.DAY_OF_MONTH)?.toString() ?: dateIso.takeLast(2)
        val dateShort = cal?.let { shortDateFormat.format(it.time) } ?: dateIso
        val monthKey = cal?.let { monthKeyFormat.format(it.time) } ?: dateIso.take(7)
        val monthLabel = cal?.let { monthLabelFormat.format(it.time) } ?: dateIso.take(7)

        val hoursSummary = if (!config.isOpen || config.operatingWindows.isEmpty()) {
            "Closed"
        } else {
            val merged = mergeOperatingWindows(config.operatingWindows)
            when {
                merged.isEmpty() -> "Closed"
                merged.size == 1 -> "${formatMinutes(merged[0].first)}–${formatMinutes(merged[0].second)}"
                else -> "${merged.size} windows (${formatMinutes(merged.first().first)}–${formatMinutes(merged.last().second)})"
            }
        }

        return DaySummaryCardModel(
            dateIso = dateIso,
            monthKey = monthKey,
            monthLabel = monthLabel,
            weekdayShort = weekdayShort,
            dayNumber = dayNumber,
            dateShortLabel = dateShort,
            isOpen = config.isOpen,
            hoursSummary = hoursSummary,
            totalSlots = slots.size,
            availableSlots = availableCount,
            reservedSlots = reservedCount,
            pendingHeldSlots = heldCount,
            pendingBidCount = pendingBidCount,
            slotsWithPendingBids = slotsWithPendingBids,
            hasOverrides = config.hasAnyOverride || slotOverridesForDate.values.any { !it.isEnabled }
        )
    }

    fun mergeOperatingWindows(windows: List<OperatingWindow>): List<Pair<Int, Int>> {
        val raw = windows.mapNotNull { w ->
            val start = parseMinutes(w.startTime)
            val end = parseMinutes(w.endTime)
            if (start != null && end != null && start < end) start to end else null
        }.sortedBy { it.first }

        if (raw.isEmpty()) return emptyList()
        val merged = mutableListOf<Pair<Int, Int>>()
        var currentStart = raw[0].first
        var currentEnd = raw[0].second
        for (i in 1 until raw.size) {
            val (nextStart, nextEnd) = raw[i]
            if (nextStart <= currentEnd) {
                if (nextEnd > currentEnd) currentEnd = nextEnd
            } else {
                merged.add(currentStart to currentEnd)
                currentStart = nextStart
                currentEnd = nextEnd
            }
        }
        merged.add(currentStart to currentEnd)
        return merged
    }

    fun parseMinutes(hhMm: String): Int? {
        val parts = hhMm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h < 0 || h > 24 || m < 0 || m > 59) return null
        if (h == 24 && m > 0) return null
        return h * 60 + m
    }

    fun formatMinutes(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun calculatePeriodMinutes(startTime: String, endTime: String): Int {
        val start = parseMinutes(startTime) ?: return 0
        val end = parseMinutes(endTime) ?: return 0
        return (end - start).coerceAtLeast(0)
    }

    fun calculateTotalProposalMinutes(periods: List<com.example.data.model.BidPeriodEntity>): Int {
        return periods.sumOf { calculatePeriodMinutes(it.startTime, it.endTime) }
    }

    fun formatHoursLabel(totalMinutes: Int): String {
        if (totalMinutes <= 0) return "0 hrs"
        return if (totalMinutes % 60 == 0) {
            val hours = totalMinutes / 60
            if (hours == 1) "1 hr" else "$hours hrs"
        } else {
            val hours = totalMinutes / 60.0
            "${String.format(Locale.US, "%.1f", hours)} hrs"
        }
    }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val windowsListAdapter = moshi.adapter<List<OperatingWindow>>(
        Types.newParameterizedType(List::class.java, OperatingWindow::class.java)
    )

    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )

    fun parseWindowsJson(json: String): List<OperatingWindow> {
        if (json.isBlank()) return emptyList()
        return try {
            windowsListAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeWindowsJson(windows: List<OperatingWindow>): String {
        return windowsListAdapter.toJson(windows)
    }

    fun serializeStringList(items: List<String>): String {
        return stringListAdapter.toJson(items)
    }

    private fun parseStringArray(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return try {
            stringListAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseIsoToUtcCalendar(dateIso: String): Calendar? {
        return try {
            val date = isoFormat.parse(dateIso.trim()) ?: return null
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                time = date
            }
        } catch (_: Exception) {
            null
        }
    }
}
