package com.example.data.repository

import com.example.data.local.EventSpaceDao
import com.example.data.model.EventSpaceEntity
import com.example.data.remote.FirestoreDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

import com.example.data.model.AddOnJsonCodec
import com.example.data.model.CustomQuestionConfig
import com.example.data.model.CustomQuestionKind
import com.example.data.model.OpenAnswerType

class EventSpaceRepository(
    private val dao: EventSpaceDao,
    private val firestoreDataSource: FirestoreDataSource? = null
) {

    val allSpaces: Flow<List<EventSpaceEntity>> = dao.getAllSpaces()

    fun getSpaceById(id: Long): Flow<EventSpaceEntity?> = dao.getSpaceById(id)

    suspend fun getSpaceByIdOnce(id: Long): EventSpaceEntity? = withContext(Dispatchers.IO) {
        dao.getSpaceByIdOnce(id)
    }

    suspend fun insertSpace(space: EventSpaceEntity): Long = withContext(Dispatchers.IO) {
        val id = dao.insertSpace(space)
        try {
            firestoreDataSource?.saveEventSpace(
                id.toString(),
                mapOf(
                    "name" to space.name,
                    "description" to space.description,
                    "spaceType" to space.spaceType,
                    "capacity" to space.capacity,
                    "address" to space.address,
                    "startingPrice" to space.startingPricePerSlot
                )
            )
        } catch (_: Exception) {
            // Offline fallback / graceful handling
        }
        id
    }

    suspend fun updateSpace(space: EventSpaceEntity) = withContext(Dispatchers.IO) {
        dao.updateSpace(space)
        try {
            firestoreDataSource?.saveEventSpace(
                space.id.toString(),
                mapOf(
                    "name" to space.name,
                    "description" to space.description,
                    "spaceType" to space.spaceType,
                    "capacity" to space.capacity,
                    "address" to space.address,
                    "startingPrice" to space.startingPricePerSlot
                )
            )
        } catch (_: Exception) {
            // Offline fallback
        }
    }

    suspend fun deleteSpace(space: EventSpaceEntity) = withContext(Dispatchers.IO) {
        dao.deleteSpace(space)
    }

    suspend fun toggleDisabled(id: Long, isDisabled: Boolean) = withContext(Dispatchers.IO) {
        dao.updateDisabledStatus(id, isDisabled)
    }

    suspend fun seedInitialDataIfEmpty() = withContext(Dispatchers.IO) {
        if (dao.countSpaces() == 0) {
            val sampleBallroomWindows = JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "w1")
                    put("startTime", "08:00")
                    put("endTime", "23:00")
                    put("daysOfWeek", JSONArray(listOf("FRI", "SAT", "SUN")))
                })
                put(JSONObject().apply {
                    put("id", "w2")
                    put("startTime", "09:00")
                    put("endTime", "18:00")
                    put("daysOfWeek", JSONArray(listOf("MON", "TUE", "WED", "THU")))
                })
            }.toString()

            val sampleStudioWindows = JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "w3")
                    put("startTime", "08:00")
                    put("endTime", "20:00")
                    put("daysOfWeek", JSONArray(listOf("MON", "TUE", "WED", "THU", "FRI", "SAT")))
                })
            }.toString()

            val ballroomQuestions = listOf(
                CustomQuestionConfig(
                    id = "q_ballroom_catering",
                    questionText = "Will you bring an external licensed caterer or alcohol service?",
                    kind = CustomQuestionKind.FIXED,
                    fixedOptions = listOf("External Licensed Caterer", "Bar / Alcohol Service", "No Food or Drinks"),
                    allowMultipleSelections = true,
                    isRequired = true
                ),
                CustomQuestionConfig(
                    id = "q_ballroom_layout",
                    questionText = "Preferred seating layout & stage notes",
                    kind = CustomQuestionKind.OPEN,
                    openAnswerType = OpenAnswerType.LONG_TEXT,
                    isRequired = false
                )
            )

            val loftQuestions = listOf(
                CustomQuestionConfig(
                    id = "q_loft_crew",
                    questionText = "Total crew / production team size",
                    kind = CustomQuestionKind.OPEN,
                    openAnswerType = OpenAnswerType.NUMBER,
                    isRequired = true
                )
            )

            val ballroom = EventSpaceEntity(
                name = "Grand Oak Ballroom",
                tags = listOf("Weddings", "Galas", "Conferences", "Banquets"),
                description = "Opulent chandelier-lit ballroom with high ceilings, parquet hardwood dance floor, and a dedicated bridal suite.",
                spaceType = "Indoor",
                capacity = 250,
                customSpecifications = mapOf(
                    "Restrooms" to "4 Private Accessible Restrooms",
                    "Audio/Visual" to "Dual 4K Laser Projectors & Wireless Shure Microphones",
                    "Kitchen" to "Commercial Catering Preparation Station"
                ),
                address = "1400 Grand Boulevard, Financial District, San Francisco",
                latitude = 37.7946,
                longitude = -122.3999,
                operatingWindowsJson = sampleBallroomWindows,
                slotDurationAmount = 60,
                slotDurationUnit = "MINUTES",
                startingPricePerSlot = 150.0,
                currency = "USD",
                unavailableDatesJson = JSONArray(listOf("2026-11-26", "2026-12-25")).toString(),
                isBiddingEnabled = true,
                minAcceptableBidPerSlot = 120.0,
                isPlatformPaymentsEnabled = false,
                additionalInfo = "Valet parking available at North Gate. Amplified music allowed until 23:00.",
                coverImageUri = "sample://ballroom",
                imageUrisJson = JSONArray(listOf("sample://ballroom", "sample://ballroom_2")).toString(),
                customQuestionsJson = AddOnJsonCodec.serializeQuestions(ballroomQuestions),
                additionalSpacesEnabled = true,
                facilitiesEnabled = true,
                isDisabled = false
            )

            val courtyardQuestions = listOf(
                CustomQuestionConfig(
                    id = "q_courtyard_tent",
                    questionText = "Do you plan to bring an outdoor tent or acoustic stage?",
                    kind = CustomQuestionKind.FIXED,
                    fixedOptions = listOf("Clear-Top Tent", "Acoustic Stage Only", "Open Lawn Setup"),
                    allowMultipleSelections = false,
                    isRequired = true
                ),
                CustomQuestionConfig(
                    id = "q_courtyard_decor",
                    questionText = "Floral or lighting setup notes",
                    kind = CustomQuestionKind.OPEN,
                    openAnswerType = OpenAnswerType.SHORT_TEXT,
                    isRequired = false
                )
            )

            val loft = EventSpaceEntity(
                name = "Downtown Creative Loft",
                tags = listOf("Photo Shoots", "Workshops", "Art Exhibits", "Pop-ups"),
                description = "Modern industrial loft with authentic exposed brick, expansive south-facing sunlight, and custom modular seating.",
                spaceType = "Indoor",
                capacity = 45,
                customSpecifications = mapOf(
                    "Lighting" to "Natural Southern Daylight & Ceiling Track Dimmer Lights",
                    "Furniture" to "6 Modular Work Tables & 45 Herman Miller Chairs",
                    "Connectivity" to "Gigabit Fiber Wi-Fi 6"
                ),
                address = "240 Mercer Street, SoMa, San Francisco",
                operatingWindowsJson = sampleStudioWindows,
                slotDurationAmount = 60,
                slotDurationUnit = "MINUTES",
                startingPricePerSlot = 65.0,
                currency = "USD",
                unavailableDatesJson = JSONArray(listOf("2026-12-01")).toString(),
                isBiddingEnabled = true,
                minAcceptableBidPerSlot = 50.0,
                isPlatformPaymentsEnabled = false,
                additionalInfo = "Freight elevator accessible from alleyway. Quiet hours begin after 21:00.",
                coverImageUri = "sample://loft",
                imageUrisJson = JSONArray(listOf("sample://loft", "sample://loft_2")).toString(),
                customQuestionsJson = AddOnJsonCodec.serializeQuestions(loftQuestions),
                additionalSpacesEnabled = true,
                facilitiesEnabled = true,
                isDisabled = false
            )

            val courtyard = EventSpaceEntity(
                name = "Sunset Garden Courtyard",
                tags = listOf("Weddings", "Receptions", "Corporate Retreats", "Pop-ups"),
                description = "Open-air botanical courtyard overlooking the bay with string canopy lighting, heated pergola lounge, and landscaped lawn.",
                spaceType = "Outdoor",
                capacity = 120,
                customSpecifications = mapOf(
                    "Lighting" to "Warm Edison String Canopy & Pathway Uplights",
                    "Parking" to "On-Site Dedicated Lot for 40 Vehicles",
                    "Audio/Visual" to "Weatherproof PA Sound System & Wireless Mic"
                ),
                address = "880 Bayfront Terrace, Marina District, San Francisco",
                latitude = 37.8044,
                longitude = -122.4368,
                operatingWindowsJson = sampleStudioWindows,
                slotDurationAmount = 60,
                slotDurationUnit = "MINUTES",
                startingPricePerSlot = 110.0,
                currency = "USD",
                unavailableDatesJson = JSONArray(listOf("2026-12-24")).toString(),
                isBiddingEnabled = false,
                minAcceptableBidPerSlot = null,
                isPlatformPaymentsEnabled = false,
                additionalInfo = "Acoustic and amplified music allowed until 21:30. Weather tents permitted upon request.",
                coverImageUri = "sample://courtyard",
                imageUrisJson = JSONArray(listOf("sample://courtyard", "sample://ballroom_2")).toString(),
                customQuestionsJson = AddOnJsonCodec.serializeQuestions(courtyardQuestions),
                additionalSpacesEnabled = true,
                facilitiesEnabled = true,
                isDisabled = false
            )

            val ballroomId = dao.insertSpace(ballroom)
            val loftId = dao.insertSpace(loft)
            val courtyardId = dao.insertSpace(courtyard)

            dao.updateSpace(
                ballroom.copy(
                    id = ballroomId,
                    linkedAdditionalSpaceIdsJson = AddOnJsonCodec.serializeLongList(listOf(courtyardId, loftId))
                )
            )
            dao.updateSpace(
                loft.copy(
                    id = loftId,
                    linkedAdditionalSpaceIdsJson = AddOnJsonCodec.serializeLongList(listOf(courtyardId))
                )
            )
            dao.updateSpace(
                courtyard.copy(
                    id = courtyardId,
                    linkedAdditionalSpaceIdsJson = AddOnJsonCodec.serializeLongList(listOf(ballroomId))
                )
            )
        }
    }
}
