package com.example.ui.catalogue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.CatalogueCategory
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.CataloguePricingMode
import com.example.data.repository.CatalogueRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CatalogueListUiState(
    val allItems: List<CatalogueItemEntity> = emptyList(),
    val filteredItems: List<CatalogueItemEntity> = emptyList(),
    val selectedCategoryFilter: String = "ALL", // "ALL", "FACILITY", "SERVICE"
    val isLoading: Boolean = false
)

data class CatalogueFormSnapshot(
    val name: String = "",
    val category: String = CatalogueCategory.FACILITY,
    val description: String = "",
    val imageUris: List<String> = emptyList(),
    val customSpecs: List<Pair<String, String>> = emptyList(),
    val pricingMode: String = CataloguePricingMode.FIXED_RATE,
    val startingPrice: String = "100.0",
    val minAcceptablePrice: String = "",
    val currency: String = "USD",
    val timeRateDurationAmount: String = "60",
    val timeRateDurationUnit: String = "MINUTES"
)

data class CatalogueFormState(
    val id: Long = 0L,
    val spaceId: Long = 0L,
    val spaceNameLabel: String = "",
    val isEditMode: Boolean = false,
    val name: String = "",
    val nameError: String? = null,
    val category: String = CatalogueCategory.FACILITY,
    val description: String = "",
    val imageUris: List<String> = emptyList(),
    val customSpecs: List<Pair<String, String>> = emptyList(),
    val pricingMode: String = CataloguePricingMode.FIXED_RATE,
    val startingPrice: String = "100.0",
    val startingPriceError: String? = null,
    val minAcceptablePrice: String = "",
    val minPriceError: String? = null,
    val currency: String = "USD",
    val timeRateDurationAmount: String = "60",
    val timeRateDurationError: String? = null,
    val timeRateDurationUnit: String = "MINUTES",
    val isDisabled: Boolean = false,
    val initialSnapshot: CatalogueFormSnapshot = CatalogueFormSnapshot(),
    val isSaving: Boolean = false
) {
    fun toSnapshot(): CatalogueFormSnapshot = CatalogueFormSnapshot(
        name = name,
        category = category,
        description = description,
        imageUris = imageUris,
        customSpecs = customSpecs,
        pricingMode = pricingMode,
        startingPrice = startingPrice,
        minAcceptablePrice = minAcceptablePrice,
        currency = currency,
        timeRateDurationAmount = timeRateDurationAmount,
        timeRateDurationUnit = timeRateDurationUnit
    )

    val hasUnsavedChanges: Boolean
        get() = toSnapshot() != initialSnapshot
}

class CatalogueViewModel(
    private val repository: CatalogueRepository
) : ViewModel() {

    private val _selectedCategoryFilter = MutableStateFlow("ALL")
    private var draftSaveHandler: ((CatalogueItemEntity) -> Unit)? = null

    val listUiState: StateFlow<CatalogueListUiState> = combine(
        repository.allItems,
        _selectedCategoryFilter
    ) { items, filter ->
        val filtered = when (filter) {
            CatalogueCategory.FACILITY -> items.filter { it.category == CatalogueCategory.FACILITY }
            CatalogueCategory.SERVICE -> items.filter { it.category == CatalogueCategory.SERVICE }
            else -> items
        }
        CatalogueListUiState(
            allItems = items,
            filteredItems = filtered,
            selectedCategoryFilter = filter,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CatalogueListUiState(isLoading = true)
    )

    private val _formState = MutableStateFlow(CatalogueFormState())
    val formState: StateFlow<CatalogueFormState> = _formState.asStateFlow()

    fun setCategoryFilter(filter: String) {
        _selectedCategoryFilter.value = filter
    }

    fun initFormForCreate(
        spaceId: Long,
        spaceName: String = "",
        defaultCategory: String = CatalogueCategory.FACILITY,
        defaultCurrency: String = "USD",
        onDraftSave: ((CatalogueItemEntity) -> Unit)? = null
    ) {
        draftSaveHandler = onDraftSave
        val initial = CatalogueFormState(
            id = 0L,
            spaceId = spaceId,
            spaceNameLabel = spaceName,
            isEditMode = false,
            category = defaultCategory,
            currency = defaultCurrency
        )
        _formState.value = initial.copy(initialSnapshot = initial.toSnapshot())
    }

    fun initFormForEdit(
        item: CatalogueItemEntity,
        spaceName: String = "",
        onDraftSave: ((CatalogueItemEntity) -> Unit)? = null
    ) {
        draftSaveHandler = onDraftSave
        val specs = item.customSpecificationsMap().map { it.key to it.value }
        val images = item.allImageUris()
        val initial = CatalogueFormState(
            id = item.id,
            spaceId = item.spaceId,
            spaceNameLabel = spaceName,
            isEditMode = true,
            name = item.name,
            category = item.category,
            description = item.description,
            imageUris = images,
            customSpecs = specs,
            pricingMode = item.pricingMode,
            startingPrice = item.startingPrice.toString(),
            minAcceptablePrice = item.minAcceptablePrice?.toString() ?: "",
            currency = item.currency,
            timeRateDurationAmount = item.timeRateAmount.toString(),
            timeRateDurationUnit = item.timeRateUnit,
            isDisabled = item.isDisabled
        )
        _formState.value = initial.copy(initialSnapshot = initial.toSnapshot())
    }

    fun updateName(value: String) {
        _formState.value = _formState.value.copy(name = value, nameError = null)
    }

    fun updateCategory(value: String) {
        _formState.value = _formState.value.copy(category = value)
    }

    fun updateDescription(value: String) {
        _formState.value = _formState.value.copy(description = value)
    }

    fun addImageUris(newUris: List<String>) {
        val clean = newUris.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        val merged = (_formState.value.imageUris + clean).distinct()
        _formState.value = _formState.value.copy(imageUris = merged)
    }

    fun removeImageUriAt(index: Int) {
        val current = _formState.value.imageUris.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _formState.value = _formState.value.copy(imageUris = current)
        }
    }

    fun addCustomSpec(label: String, value: String) {
        if (label.isBlank() || value.isBlank()) return
        _formState.value = _formState.value.copy(
            customSpecs = _formState.value.customSpecs + (label.trim() to value.trim())
        )
    }

    fun updateCustomSpec(index: Int, label: String, value: String) {
        val current = _formState.value.customSpecs.toMutableList()
        if (index in current.indices) {
            current[index] = label to value
            _formState.value = _formState.value.copy(customSpecs = current)
        }
    }

    fun removeCustomSpec(index: Int) {
        val current = _formState.value.customSpecs.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _formState.value = _formState.value.copy(customSpecs = current)
        }
    }

    fun updatePricingMode(mode: String) {
        _formState.value = _formState.value.copy(pricingMode = mode, timeRateDurationError = null)
    }

    fun updateStartingPrice(value: String) {
        _formState.value = _formState.value.copy(startingPrice = value, startingPriceError = null)
    }

    fun updateMinAcceptablePrice(value: String) {
        _formState.value = _formState.value.copy(minAcceptablePrice = value, minPriceError = null)
    }

    fun updateCurrency(value: String) {
        _formState.value = _formState.value.copy(currency = value)
    }

    fun updateTimeRateDurationAmount(value: String) {
        _formState.value = _formState.value.copy(timeRateDurationAmount = value, timeRateDurationError = null)
    }

    fun updateTimeRateDurationUnit(unit: String) {
        _formState.value = _formState.value.copy(timeRateDurationUnit = unit, timeRateDurationError = null)
    }

    fun setItemDisabled(itemId: Long, isDisabled: Boolean) {
        viewModelScope.launch {
            repository.toggleDisabled(itemId, isDisabled)
        }
    }

    fun deleteItem(item: CatalogueItemEntity) {
        viewModelScope.launch {
            repository.deleteItem(item)
        }
    }

    fun saveItem(onSuccess: () -> Unit): Boolean {
        val state = _formState.value
        val trimmedName = state.name.trim()
        var nameErr: String? = null
        if (trimmedName.isBlank()) {
            nameErr = "Name is required"
        }

        val priceVal = state.startingPrice.toDoubleOrNull()
        var priceErr: String? = null
        if (priceVal == null || priceVal < 0.0) {
            priceErr = "Enter a valid non-negative starting price"
        }

        var minPriceVal: Double? = null
        var minPriceErr: String? = null
        if (state.minAcceptablePrice.isNotBlank()) {
            minPriceVal = state.minAcceptablePrice.toDoubleOrNull()
            if (minPriceVal == null || minPriceVal < 0.0) {
                minPriceErr = "Enter a valid non-negative minimum price"
            } else if (priceVal != null && minPriceVal > priceVal) {
                minPriceErr = "Private minimum should not exceed starting price"
            }
        }

        var durationAmt = state.timeRateDurationAmount.toIntOrNull() ?: 60
        var durationErr: String? = null
        if (state.pricingMode == CataloguePricingMode.TIME_RATE) {
            val parsed = state.timeRateDurationAmount.toIntOrNull()
            if (parsed == null || parsed <= 0) {
                durationErr = "Enter a positive billing unit"
            } else if (state.timeRateDurationUnit == "MINUTES" && parsed > 1440) {
                durationErr = "Minutes cannot exceed 1,440"
            } else if (state.timeRateDurationUnit == "HOURS" && parsed > 24) {
                durationErr = "Hours cannot exceed 24"
            } else {
                durationAmt = parsed
            }
        }

        if (nameErr != null || priceErr != null || minPriceErr != null || durationErr != null) {
            _formState.value = state.copy(
                nameError = nameErr,
                startingPriceError = priceErr,
                minPriceError = minPriceErr,
                timeRateDurationError = durationErr
            )
            return false
        }

        val specsMap = linkedMapOf<String, String>()
        state.customSpecs
            .filter { it.first.isNotBlank() }
            .forEach { specsMap[it.first.trim()] = it.second.trim() }

        val entity = CatalogueItemEntity(
            id = state.id,
            spaceId = state.spaceId,
            name = trimmedName,
            category = state.category,
            description = state.description.trim(),
            imageUrisJson = AddOnJsonCodec.serializeStringList(state.imageUris),
            customSpecificationsJson = AddOnJsonCodec.serializeStringMap(specsMap),
            pricingMode = state.pricingMode,
            timeRateAmount = durationAmt,
            timeRateUnit = state.timeRateDurationUnit,
            startingPrice = priceVal ?: 0.0,
            minAcceptablePrice = minPriceVal,
            currency = state.currency,
            isDisabled = state.isDisabled
        )

        val localDraftHandler = draftSaveHandler
        if (localDraftHandler != null) {
            localDraftHandler(entity)
            _formState.value = state.copy(initialSnapshot = state.toSnapshot())
            onSuccess()
            return true
        }

        _formState.value = state.copy(isSaving = true)
        viewModelScope.launch {
            if (state.isEditMode && state.id > 0L) {
                repository.updateItem(entity)
            } else {
                repository.insertItem(entity)
            }
            _formState.value = _formState.value.copy(
                isSaving = false,
                initialSnapshot = _formState.value.toSnapshot()
            )
            onSuccess()
        }
        return true
    }
}
