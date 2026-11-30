package com.example.ui.eventspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.CustomQuestionConfig
import com.example.data.model.EventSpaceEntity
import com.example.data.model.OperatingWindow
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.EventSpaceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class EventSpaceListUiState(
    val spaces: List<EventSpaceEntity> = emptyList(),
    val catalogueItems: List<CatalogueItemEntity> = emptyList(),
    val isLoading: Boolean = false
)

/**
 * Snapshot of editable fields used to detect whether anything has changed
 * across any of the 3 wizard steps (Details, Schedule & Location, Bidding & Add-Ons).
 */
data class EventSpaceFormSnapshot(
    val name: String = "",
    val imageUris: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val description: String = "",
    val spaceType: String = "Indoor",
    val capacity: String = "50",
    val customSpecs: List<Pair<String, String>> = emptyList(),
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val operatingWindows: List<OperatingWindow> = emptyList(),
    val slotDurationAmount: String = "60",
    val slotDurationUnit: String = "MINUTES",
    val startingPricePerSlot: String = "50.0",
    val currency: String = "USD",
    val unavailableDates: List<String> = emptyList(),
    val isBiddingEnabled: Boolean = true,
    val minAcceptableBidPerSlot: String = "40.0",
    val additionalInfo: String = "",
    val customQuestions: List<CustomQuestionConfig> = emptyList(),
    val additionalSpacesEnabled: Boolean = false,
    val linkedAdditionalSpaceIds: List<Long> = emptyList(),
    val facilitiesEnabled: Boolean = false,
    val draftFacilities: List<CatalogueItemEntity> = emptyList()
)

data class EventSpaceFormState(
    val id: Long = 0,
    val isEditMode: Boolean = false,
    val currentStep: Int = 0, // 0 = Step 1 (Details), 1 = Step 2 (Schedule), 2 = Step 3 (Bidding & Add-Ons)
    val name: String = "",
    val nameError: String? = null,
    val coverImageUri: String? = null,
    val imageUris: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val newTagInput: String = "",
    val description: String = "",
    val spaceType: String = "Indoor", // "Indoor", "Outdoor", "Hybrid"
    val capacity: String = "50",
    val capacityError: String? = null,
    val customSpecs: List<Pair<String, String>> = emptyList(),
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val operatingWindows: List<OperatingWindow> = listOf(
        OperatingWindow(startTime = "09:00", endTime = "17:00", daysOfWeek = listOf("MON", "TUE", "WED", "THU", "FRI"))
    ),
    val slotDurationAmount: String = "60",
    val slotDurationError: String? = null,
    val slotDurationUnit: String = "MINUTES", // "MINUTES" or "HOURS"
    val startingPricePerSlot: String = "50.0",
    val priceError: String? = null,
    val currency: String = "USD",
    val unavailableDates: List<String> = emptyList(),
    val isBiddingEnabled: Boolean = true,
    val minAcceptableBidPerSlot: String = "40.0",
    val minBidError: String? = null,
    val additionalInfo: String = "",
    val customQuestions: List<CustomQuestionConfig> = emptyList(),
    val additionalSpacesEnabled: Boolean = false,
    val linkedAdditionalSpaceIds: List<Long> = emptyList(),
    val facilitiesEnabled: Boolean = false,
    val draftFacilities: List<CatalogueItemEntity> = emptyList(), // Used only while creating a brand-new unsaved space (id == 0L)
    val isDisabled: Boolean = false,
    val initialSnapshot: EventSpaceFormSnapshot = EventSpaceFormSnapshot(),
    val isSaving: Boolean = false,
    val saveErrorMessage: String? = null
) {
    fun toSnapshot(): EventSpaceFormSnapshot = EventSpaceFormSnapshot(
        name = name,
        imageUris = imageUris,
        tags = tags,
        description = description,
        spaceType = spaceType,
        capacity = capacity,
        customSpecs = customSpecs,
        address = address,
        latitude = latitude,
        longitude = longitude,
        operatingWindows = operatingWindows,
        slotDurationAmount = slotDurationAmount,
        slotDurationUnit = slotDurationUnit,
        startingPricePerSlot = startingPricePerSlot,
        currency = currency,
        unavailableDates = unavailableDates,
        isBiddingEnabled = isBiddingEnabled,
        minAcceptableBidPerSlot = minAcceptableBidPerSlot,
        additionalInfo = additionalInfo,
        customQuestions = customQuestions,
        additionalSpacesEnabled = additionalSpacesEnabled,
        linkedAdditionalSpaceIds = linkedAdditionalSpaceIds,
        facilitiesEnabled = facilitiesEnabled,
        draftFacilities = draftFacilities
    )

    val hasUnsavedChanges: Boolean
        get() = toSnapshot() != initialSnapshot

    val step1HasError: Boolean
        get() = nameError != null || capacityError != null

    val step2HasError: Boolean
        get() = slotDurationError != null || priceError != null

    val step3HasError: Boolean
        get() = minBidError != null
}

class EventSpaceViewModel(
    private val repository: EventSpaceRepository,
    private val catalogueRepository: CatalogueRepository
) : ViewModel() {

    private var nextTempDraftFacilityId: Long = -1L

    val listUiState: StateFlow<EventSpaceListUiState> = combine(
        repository.allSpaces,
        catalogueRepository.allItems
    ) { spaces, catalogueItems ->
        EventSpaceListUiState(
            spaces = spaces,
            catalogueItems = catalogueItems,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EventSpaceListUiState(isLoading = true)
    )

    private val _formState = MutableStateFlow(EventSpaceFormState())
    val formState: StateFlow<EventSpaceFormState> = _formState.asStateFlow()

    private val _selectedSpace = MutableStateFlow<EventSpaceEntity?>(null)
    val selectedSpace: StateFlow<EventSpaceEntity?> = _selectedSpace.asStateFlow()

    fun selectSpace(space: EventSpaceEntity?) {
        _selectedSpace.value = space
    }

    fun toggleSpaceDisabled(space: EventSpaceEntity) {
        setSpaceDisabled(space.id, !space.isDisabled)
    }

    fun setSpaceDisabled(spaceId: Long, isDisabled: Boolean) {
        viewModelScope.launch {
            repository.toggleDisabled(spaceId, isDisabled)
            if (_selectedSpace.value?.id == spaceId) {
                _selectedSpace.value = _selectedSpace.value?.copy(isDisabled = isDisabled)
            }
        }
    }

    fun setSpaceFacilitiesEnabled(space: EventSpaceEntity, enabled: Boolean) {
        viewModelScope.launch {
            val updated = space.copy(facilitiesEnabled = enabled)
            repository.updateSpace(updated)
            if (_selectedSpace.value?.id == space.id) {
                _selectedSpace.value = updated
            }
        }
    }

    fun initFormForCreate(
        defaultCurrency: String = "USD",
        defaultSlotDurationAmount: Int = 60,
        defaultSlotDurationUnit: String = "MINUTES",
        defaultBiddingEnabled: Boolean = true
    ) {
        val defaultWindows = listOf(
            OperatingWindow(
                id = "default_win_1",
                startTime = "09:00",
                endTime = "17:00",
                daysOfWeek = listOf("MON", "TUE", "WED", "THU", "FRI")
            )
        )
        val initial = EventSpaceFormState(
            isEditMode = false,
            currentStep = 0,
            operatingWindows = defaultWindows,
            currency = defaultCurrency.trim().uppercase().ifBlank { "USD" },
            slotDurationAmount = defaultSlotDurationAmount.coerceAtLeast(1).toString(),
            slotDurationUnit = if (defaultSlotDurationUnit == "HOURS") "HOURS" else "MINUTES",
            isBiddingEnabled = defaultBiddingEnabled
        )
        _formState.value = initial.copy(initialSnapshot = initial.toSnapshot())
    }

    fun initFormForEdit(space: EventSpaceEntity) {
        val parsedWindows = parseWindowsJson(space.operatingWindowsJson)
        val parsedDates = parseDatesJson(space.unavailableDatesJson)
        val specsList = space.customSpecifications.map { it.key to it.value }
        val images = space.allImageUris()
        val effectiveWindows = if (parsedWindows.isNotEmpty()) parsedWindows else listOf(OperatingWindow(id = "default_win_1"))

        val initial = EventSpaceFormState(
            id = space.id,
            isEditMode = true,
            currentStep = 0,
            name = space.name,
            coverImageUri = images.firstOrNull(),
            imageUris = images,
            tags = space.tags,
            description = space.description,
            spaceType = space.spaceType,
            capacity = space.capacity.toString(),
            customSpecs = specsList,
            address = space.address,
            latitude = space.latitude,
            longitude = space.longitude,
            operatingWindows = effectiveWindows,
            slotDurationAmount = space.slotDurationAmount.toString(),
            slotDurationUnit = space.slotDurationUnit,
            startingPricePerSlot = space.startingPricePerSlot.toString(),
            currency = space.currency,
            unavailableDates = parsedDates,
            isBiddingEnabled = space.isBiddingEnabled,
            minAcceptableBidPerSlot = space.minAcceptableBidPerSlot?.toString() ?: "",
            additionalInfo = space.additionalInfo,
            customQuestions = space.customQuestions(),
            additionalSpacesEnabled = space.additionalSpacesEnabled || space.linkedAdditionalSpaceIds().isNotEmpty(),
            linkedAdditionalSpaceIds = space.linkedAdditionalSpaceIds(),
            facilitiesEnabled = space.facilitiesEnabled,
            draftFacilities = emptyList(),
            isDisabled = space.isDisabled
        )
        _formState.value = initial.copy(initialSnapshot = initial.toSnapshot())
    }

    fun setCurrentStep(step: Int) {
        _formState.value = _formState.value.copy(currentStep = step.coerceIn(0, 2))
    }

    fun updateName(name: String) {
        _formState.value = _formState.value.copy(name = name, nameError = null)
    }

    fun updateCoverImageUri(uri: String?) {
        val updated = if (uri.isNullOrBlank()) emptyList() else listOf(uri)
        _formState.value = _formState.value.copy(
            coverImageUri = updated.firstOrNull(),
            imageUris = updated
        )
    }

    fun addImageUris(newUris: List<String>) {
        val clean = newUris.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        val merged = (_formState.value.imageUris + clean).distinct()
        _formState.value = _formState.value.copy(
            imageUris = merged,
            coverImageUri = merged.firstOrNull()
        )
    }

    fun removeImageUriAt(index: Int) {
        val current = _formState.value.imageUris.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _formState.value = _formState.value.copy(
                imageUris = current,
                coverImageUri = current.firstOrNull()
            )
        }
    }

    fun updateNewTagInput(tag: String) {
        _formState.value = _formState.value.copy(newTagInput = tag)
    }

    fun addTag(tag: String) {
        val trimmed = tag.trim()
        if (trimmed.isNotBlank() && !trimmed.contains(";") && !_formState.value.tags.contains(trimmed)) {
            _formState.value = _formState.value.copy(
                tags = _formState.value.tags + trimmed,
                newTagInput = ""
            )
        }
    }

    fun removeTag(tag: String) {
        _formState.value = _formState.value.copy(
            tags = _formState.value.tags - tag
        )
    }

    fun updateDescription(description: String) {
        _formState.value = _formState.value.copy(description = description)
    }

    fun updateSpaceType(type: String) {
        _formState.value = _formState.value.copy(spaceType = type)
    }

    fun updateCapacity(capacity: String) {
        _formState.value = _formState.value.copy(capacity = capacity, capacityError = null)
    }

    fun addCustomSpec(label: String = "", value: String = "") {
        _formState.value = _formState.value.copy(
            customSpecs = _formState.value.customSpecs + (label to value)
        )
    }

    fun removeCustomSpec(index: Int) {
        val current = _formState.value.customSpecs.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _formState.value = _formState.value.copy(customSpecs = current)
        }
    }

    fun updateCustomSpec(index: Int, label: String, value: String) {
        val current = _formState.value.customSpecs.toMutableList()
        if (index in current.indices) {
            current[index] = label to value
            _formState.value = _formState.value.copy(customSpecs = current)
        }
    }

    fun updateAddress(address: String) {
        _formState.value = _formState.value.copy(address = address)
    }

    fun updateGpsCoordinates(
        latitude: Double,
        longitude: Double,
        suggestedAddress: String? = null
    ) {
        val current = _formState.value
        val nextAddress = if (current.address.isBlank() && !suggestedAddress.isNullOrBlank()) {
            suggestedAddress
        } else {
            current.address
        }
        _formState.value = current.copy(
            address = nextAddress,
            latitude = latitude,
            longitude = longitude
        )
    }

    fun clearGpsCoordinates() {
        _formState.value = _formState.value.copy(
            latitude = null,
            longitude = null
        )
    }

    fun addOperatingWindow(
        startTime: String = "09:00",
        endTime: String = "17:00",
        daysOfWeek: List<String> = listOf("SAT", "SUN")
    ) {
        val newWindow = OperatingWindow(
            startTime = startTime,
            endTime = endTime,
            daysOfWeek = daysOfWeek
        )
        _formState.value = _formState.value.copy(
            operatingWindows = _formState.value.operatingWindows + newWindow
        )
    }

    fun removeOperatingWindow(id: String) {
        if (_formState.value.operatingWindows.size > 1) {
            _formState.value = _formState.value.copy(
                operatingWindows = _formState.value.operatingWindows.filter { it.id != id }
            )
        }
    }

    fun updateOperatingWindow(window: OperatingWindow) {
        _formState.value = _formState.value.copy(
            operatingWindows = _formState.value.operatingWindows.map { if (it.id == window.id) window else it }
        )
    }

    fun updateSlotDurationAmount(amount: String) {
        _formState.value = _formState.value.copy(slotDurationAmount = amount, slotDurationError = null)
    }

    fun updateSlotDurationUnit(unit: String) {
        _formState.value = _formState.value.copy(slotDurationUnit = unit, slotDurationError = null)
    }

    fun updateStartingPrice(price: String) {
        _formState.value = _formState.value.copy(startingPricePerSlot = price, priceError = null)
    }

    fun updateCurrency(currency: String) {
        _formState.value = _formState.value.copy(currency = currency)
    }

    fun addUnavailableDate(dateStr: String) {
        val trimmed = dateStr.trim()
        if (trimmed.isNotBlank() && !_formState.value.unavailableDates.contains(trimmed)) {
            _formState.value = _formState.value.copy(
                unavailableDates = _formState.value.unavailableDates + trimmed
            )
        }
    }

    fun removeUnavailableDate(dateStr: String) {
        _formState.value = _formState.value.copy(
            unavailableDates = _formState.value.unavailableDates - dateStr
        )
    }

    fun toggleBidding(enabled: Boolean) {
        _formState.value = _formState.value.copy(isBiddingEnabled = enabled)
    }

    fun updateMinBid(amount: String) {
        _formState.value = _formState.value.copy(minAcceptableBidPerSlot = amount, minBidError = null)
    }

    fun updateAdditionalInfo(info: String) {
        _formState.value = _formState.value.copy(additionalInfo = info)
    }

    fun addCustomQuestion(question: CustomQuestionConfig) {
        val trimmedText = question.questionText.trim()
        if (trimmedText.isBlank()) return
        val cleaned = question.copy(
            questionText = trimmedText,
            fixedOptions = question.fixedOptions.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        )
        _formState.value = _formState.value.copy(
            customQuestions = _formState.value.customQuestions + cleaned
        )
    }

    fun removeCustomQuestion(questionId: String) {
        _formState.value = _formState.value.copy(
            customQuestions = _formState.value.customQuestions.filterNot { it.id == questionId }
        )
    }

    fun toggleAdditionalSpacesEnabled(enabled: Boolean) {
        _formState.value = _formState.value.copy(additionalSpacesEnabled = enabled)
    }

    fun addLinkedAdditionalSpace(spaceId: Long) {
        if (spaceId == _formState.value.id) return
        val current = _formState.value.linkedAdditionalSpaceIds
        if (spaceId !in current) {
            _formState.value = _formState.value.copy(linkedAdditionalSpaceIds = current + spaceId)
        }
    }

    fun removeLinkedAdditionalSpace(spaceId: Long) {
        _formState.value = _formState.value.copy(
            linkedAdditionalSpaceIds = _formState.value.linkedAdditionalSpaceIds - spaceId
        )
    }

    fun toggleFacilitiesEnabled(enabled: Boolean) {
        _formState.value = _formState.value.copy(facilitiesEnabled = enabled)
    }

    fun upsertDraftFacility(item: CatalogueItemEntity) {
        val current = _formState.value.draftFacilities
        val updated = if (item.id < 0L && current.any { it.id == item.id }) {
            current.map { if (it.id == item.id) item else it }
        } else {
            val assignedId = if (item.id < 0L) item.id else nextTempDraftFacilityId--
            current + item.copy(id = assignedId)
        }
        _formState.value = _formState.value.copy(draftFacilities = updated)
    }

    fun setDraftFacilityDisabled(tempId: Long, isDisabled: Boolean) {
        _formState.value = _formState.value.copy(
            draftFacilities = _formState.value.draftFacilities.map {
                if (it.id == tempId) it.copy(isDisabled = isDisabled) else it
            }
        )
    }

    fun deleteDraftFacility(tempId: Long) {
        _formState.value = _formState.value.copy(
            draftFacilities = _formState.value.draftFacilities.filterNot { it.id == tempId }
        )
    }

    fun saveSpace(onSuccess: (EventSpaceEntity) -> Unit): Boolean {
        val state = _formState.value
        var firstErrorStep: Int? = null

        // Step 1 validations
        val nameTrimmed = state.name.trim()
        var nameErr: String? = null
        if (nameTrimmed.isBlank()) {
            nameErr = "Event space name is required"
            if (firstErrorStep == null) firstErrorStep = 0
        }

        val capInt = state.capacity.toIntOrNull()
        var capErr: String? = null
        if (capInt == null || capInt <= 0) {
            capErr = "Please enter a valid positive capacity"
            if (firstErrorStep == null) firstErrorStep = 0
        }

        // Step 2 validations
        val slotAmount = state.slotDurationAmount.toIntOrNull()
        var slotErr: String? = null
        if (slotAmount == null || slotAmount <= 0) {
            slotErr = "Enter a valid positive duration"
            if (firstErrorStep == null) firstErrorStep = 1
        } else if (state.slotDurationUnit == "MINUTES" && slotAmount > 1440) {
            slotErr = "Minutes cannot exceed 1,440 (24 hours)"
            if (firstErrorStep == null) firstErrorStep = 1
        } else if (state.slotDurationUnit == "HOURS" && slotAmount > 24) {
            slotErr = "Hours cannot exceed 24"
            if (firstErrorStep == null) firstErrorStep = 1
        }

        val startingPrice = state.startingPricePerSlot.toDoubleOrNull()
        var priceErr: String? = null
        if (startingPrice == null || startingPrice < 0) {
            priceErr = "Enter a valid non-negative starting price"
            if (firstErrorStep == null) firstErrorStep = 1
        }

        // Step 3 validations
        var minBidDouble: Double? = null
        var minBidErr: String? = null
        if (state.isBiddingEnabled && state.minAcceptableBidPerSlot.isNotBlank()) {
            minBidDouble = state.minAcceptableBidPerSlot.toDoubleOrNull()
            if (minBidDouble == null || minBidDouble < 0) {
                minBidErr = "Enter a valid non-negative minimum bid"
                if (firstErrorStep == null) firstErrorStep = 2
            } else if (startingPrice != null && minBidDouble > startingPrice) {
                minBidErr = "Minimum acceptable bid should not exceed starting price"
                if (firstErrorStep == null) firstErrorStep = 2
            }
        }

        if (firstErrorStep != null) {
            _formState.value = state.copy(
                currentStep = firstErrorStep,
                nameError = nameErr,
                capacityError = capErr,
                slotDurationError = slotErr,
                priceError = priceErr,
                minBidError = minBidErr
            )
            return false
        }

        val windowsJson = JSONArray().apply {
            state.operatingWindows.forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("startTime", w.startTime)
                    put("endTime", w.endTime)
                    put("daysOfWeek", JSONArray(w.daysOfWeek))
                })
            }
        }.toString()

        val datesJson = JSONArray(state.unavailableDates).toString()
        val imagesJson = JSONArray(state.imageUris).toString()
        val specsMap = linkedMapOf<String, String>()
        state.customSpecs
            .filter { it.first.isNotBlank() }
            .forEach { specsMap[it.first.trim()] = it.second.trim() }

        val entity = EventSpaceEntity(
            id = state.id,
            name = nameTrimmed,
            tags = state.tags,
            description = state.description.trim(),
            spaceType = state.spaceType,
            capacity = capInt ?: 50,
            customSpecifications = specsMap,
            address = state.address.trim(),
            latitude = state.latitude,
            longitude = state.longitude,
            operatingWindowsJson = windowsJson,
            slotDurationAmount = slotAmount ?: 60,
            slotDurationUnit = state.slotDurationUnit,
            startingPricePerSlot = startingPrice ?: 50.0,
            currency = state.currency,
            unavailableDatesJson = datesJson,
            isBiddingEnabled = state.isBiddingEnabled,
            minAcceptableBidPerSlot = minBidDouble,
            isPlatformPaymentsEnabled = false,
            additionalInfo = state.additionalInfo.trim(),
            coverImageUri = state.imageUris.firstOrNull(),
            imageUrisJson = imagesJson,
            isDisabled = state.isDisabled,
            customQuestionsJson = AddOnJsonCodec.serializeQuestions(state.customQuestions),
            additionalSpacesEnabled = state.additionalSpacesEnabled,
            linkedAdditionalSpaceIdsJson = AddOnJsonCodec.serializeLongList(
                if (state.additionalSpacesEnabled) {
                    state.linkedAdditionalSpaceIds.filter { it != state.id }
                } else {
                    emptyList()
                }
            ),
            facilitiesEnabled = state.facilitiesEnabled
        )

        _formState.value = _formState.value.copy(isSaving = true)

        viewModelScope.launch {
            if (state.isEditMode && state.id > 0) {
                repository.updateSpace(entity)
                _selectedSpace.value = entity
            } else {
                val newId = repository.insertSpace(entity)
                // Persist any Facilities & Services configured during initial space creation
                state.draftFacilities.forEach { draft ->
                    catalogueRepository.insertItem(
                        draft.copy(id = 0L, spaceId = newId)
                    )
                }
                _selectedSpace.value = entity.copy(id = newId)
            }
            _formState.value = _formState.value.copy(
                isSaving = false,
                initialSnapshot = _formState.value.toSnapshot()
            )
            onSuccess(_selectedSpace.value ?: entity)
        }

        return true
    }

    private fun parseWindowsJson(json: String): List<OperatingWindow> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<OperatingWindow>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val daysArr = obj.optJSONArray("daysOfWeek") ?: JSONArray()
                val days = mutableListOf<String>()
                for (j in 0 until daysArr.length()) {
                    days.add(daysArr.getString(j))
                }
                list.add(
                    OperatingWindow(
                        id = obj.optString("id", i.toString()),
                        startTime = obj.optString("startTime", "09:00"),
                        endTime = obj.optString("endTime", "17:00"),
                        daysOfWeek = days
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseDatesJson(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                list.add(arr.getString(i))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
