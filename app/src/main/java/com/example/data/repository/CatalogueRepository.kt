package com.example.data.repository

import com.example.data.local.CatalogueDao
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.CatalogueCategory
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.CataloguePricingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CatalogueRepository(private val dao: CatalogueDao) {

    val allItems: Flow<List<CatalogueItemEntity>> = dao.observeAllItems()

    fun observeItemsForSpace(spaceId: Long): Flow<List<CatalogueItemEntity>> = dao.observeItemsForSpace(spaceId)

    suspend fun getItemsForSpaceOnce(spaceId: Long): List<CatalogueItemEntity> = withContext(Dispatchers.IO) {
        dao.getItemsForSpaceOnce(spaceId)
    }

    fun observeItemById(id: Long): Flow<CatalogueItemEntity?> = dao.observeItemById(id)

    suspend fun getItemByIdOnce(id: Long): CatalogueItemEntity? = withContext(Dispatchers.IO) {
        dao.getItemByIdOnce(id)
    }

    suspend fun insertItem(item: CatalogueItemEntity): Long = withContext(Dispatchers.IO) {
        dao.insertItem(item)
    }

    suspend fun updateItem(item: CatalogueItemEntity) = withContext(Dispatchers.IO) {
        dao.updateItem(item)
    }

    suspend fun deleteItem(item: CatalogueItemEntity) = withContext(Dispatchers.IO) {
        dao.deleteItem(item)
    }

    suspend fun deleteItemsForSpace(spaceId: Long) = withContext(Dispatchers.IO) {
        dao.deleteItemsForSpace(spaceId)
    }

    suspend fun toggleDisabled(id: Long, isDisabled: Boolean) = withContext(Dispatchers.IO) {
        dao.updateDisabledStatus(id, isDisabled)
    }

    /**
     * Seeds space-owned Facilities & Services directly onto each Event Space (strict isolation).
     */
    suspend fun seedInitialFacilitiesForSpaces(
        ballroomId: Long,
        loftId: Long,
        courtyardId: Long
    ) = withContext(Dispatchers.IO) {
        if (dao.countItems() > 0) return@withContext

        // Grand Oak Ballroom Facilities & Services
        dao.insertItem(
            CatalogueItemEntity(
                spaceId = ballroomId,
                name = "VIP Green Room & Prep Suite",
                category = CatalogueCategory.FACILITY,
                description = "Private adjacent lounge with illuminated vanity mirrors, garment racks, mini-fridge, and keyed entry for speakers or bridal parties.",
                customSpecificationsJson = AddOnJsonCodec.serializeStringMap(
                    mapOf(
                        "Capacity" to "Up to 12 guests",
                        "Amenities" to "Private restroom, steamer, espresso bar",
                        "Access" to "Direct backstage hallway connection"
                    )
                ),
                imageUrisJson = AddOnJsonCodec.serializeStringList(listOf("sample://loft")),
                pricingMode = CataloguePricingMode.FIXED_RATE,
                startingPrice = 180.0,
                minAcceptablePrice = 140.0,
                currency = "USD",
                isDisabled = false
            )
        )
        dao.insertItem(
            CatalogueItemEntity(
                spaceId = ballroomId,
                name = "Commercial Catering Prep Kitchen",
                category = CatalogueCategory.FACILITY,
                description = "Dedicated warming ovens, stainless steel prep tables, commercial ice machine, and loading dock access for licensed caterers.",
                customSpecificationsJson = AddOnJsonCodec.serializeStringMap(
                    mapOf(
                        "Equipment" to "2 convection ovens, walk-in cooler, 3 prep counters",
                        "Power" to "Dedicated 240V circuits"
                    )
                ),
                imageUrisJson = AddOnJsonCodec.serializeStringList(listOf("sample://ballroom_2")),
                pricingMode = CataloguePricingMode.TIME_RATE,
                timeRateAmount = 60,
                timeRateUnit = "MINUTES",
                startingPrice = 75.0,
                minAcceptablePrice = 60.0,
                currency = "USD",
                isDisabled = false
            )
        )
        dao.insertItem(
            CatalogueItemEntity(
                spaceId = ballroomId,
                name = "Dedicated AV & Lighting Technician",
                category = CatalogueCategory.SERVICE,
                description = "On-site sound engineer and lighting operator managing wireless microphones, projection switching, and custom ambiance cues.",
                customSpecificationsJson = AddOnJsonCodec.serializeStringMap(
                    mapOf(
                        "Coverage" to "Sound check + live event operation",
                        "Gear Managed" to "PA mixer, 4K projectors, uplighting console"
                    )
                ),
                imageUrisJson = AddOnJsonCodec.serializeStringList(listOf("sample://loft_2")),
                pricingMode = CataloguePricingMode.TIME_RATE,
                timeRateAmount = 60,
                timeRateUnit = "MINUTES",
                startingPrice = 95.0,
                minAcceptablePrice = 75.0,
                currency = "USD",
                isDisabled = false
            )
        )

        // Downtown Creative Loft Facilities & Services
        dao.insertItem(
            CatalogueItemEntity(
                spaceId = loftId,
                name = "Studio Lighting & Grip Kit",
                category = CatalogueCategory.FACILITY,
                description = "Complete studio strobe kit, C-stands, softboxes, seamless paper backdrops, and freight-cart load-in.",
                customSpecificationsJson = AddOnJsonCodec.serializeStringMap(
                    mapOf(
                        "Lighting" to "3 Profoto strobes + 2 continuous LED panels",
                        "Backdrops" to "White, Charcoal, and Sand 9ft rolls"
                    )
                ),
                imageUrisJson = AddOnJsonCodec.serializeStringList(listOf("sample://loft_2")),
                pricingMode = CataloguePricingMode.FIXED_RATE,
                startingPrice = 120.0,
                minAcceptablePrice = 95.0,
                currency = "USD",
                isDisabled = false
            )
        )
        dao.insertItem(
            CatalogueItemEntity(
                spaceId = loftId,
                name = "On-Site Production Assistant",
                category = CatalogueCategory.SERVICE,
                description = "Dedicated studio host assisting with freight elevator access, lighting resets, and refreshment setup.",
                customSpecificationsJson = AddOnJsonCodec.serializeStringMap(
                    mapOf(
                        "Staffing" to "1 studio production coordinator"
                    )
                ),
                imageUrisJson = AddOnJsonCodec.serializeStringList(listOf("sample://loft")),
                pricingMode = CataloguePricingMode.TIME_RATE,
                timeRateAmount = 60,
                timeRateUnit = "MINUTES",
                startingPrice = 45.0,
                minAcceptablePrice = 35.0,
                currency = "USD",
                isDisabled = false
            )
        )

        // Sunset Garden Courtyard Facilities & Services
        dao.insertItem(
            CatalogueItemEntity(
                spaceId = courtyardId,
                name = "Outdoor Patio Heaters & Canopy Set",
                category = CatalogueCategory.FACILITY,
                description = "Six commercial propane patio heaters and weather-resistant cocktail tenting for evening bay breezes.",
                customSpecificationsJson = AddOnJsonCodec.serializeStringMap(
                    mapOf(
                        "Coverage" to "6 pyramid heaters + 20x20ft clear-top canopy"
                    )
                ),
                imageUrisJson = AddOnJsonCodec.serializeStringList(listOf("sample://ballroom")),
                pricingMode = CataloguePricingMode.FIXED_RATE,
                startingPrice = 210.0,
                minAcceptablePrice = 175.0,
                currency = "USD",
                isDisabled = false
            )
        )
        dao.insertItem(
            CatalogueItemEntity(
                spaceId = courtyardId,
                name = "Full Event Setup & Teardown Crew",
                category = CatalogueCategory.SERVICE,
                description = "Four-person hospitality crew handling custom floor-plan table/chair placement, linens, and post-event reset.",
                customSpecificationsJson = AddOnJsonCodec.serializeStringMap(
                    mapOf(
                        "Staffing" to "4 uniformed venue staff",
                        "Turnaround" to "Includes pre-event staging & post-event cleanup"
                    )
                ),
                imageUrisJson = AddOnJsonCodec.serializeStringList(listOf("sample://ballroom_2")),
                pricingMode = CataloguePricingMode.FIXED_RATE,
                startingPrice = 240.0,
                minAcceptablePrice = 190.0,
                currency = "USD",
                isDisabled = false
            )
        )
    }
}
