package com.example.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ConfirmedBookingStatus
import com.example.data.model.EventSpaceEntity
import com.example.data.model.HostTypeOptions
import com.example.data.model.ProfileRole
import com.example.data.model.UserProfileEntity
import com.example.data.repository.BookingRepository
import com.example.data.repository.EventSpaceRepository
import com.example.data.repository.UserProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileOverviewUiState(
    val ownerProfile: UserProfileEntity = defaultOwnerProfile(),
    val customerProfile: UserProfileEntity = defaultCustomerProfile(),
    val isVenueManagementEnabled: Boolean = false,
    val ownerActiveSpaces: List<EventSpaceEntity> = emptyList(),
    val ownerCompletedBookingsCount: Int = 0,
    val ownerConfirmedBookingsCount: Int = 0,
    val customerConfirmedBookingsCount: Int = 0
)

data class ProfileEditorSnapshot(
    val displayName: String,
    val hostType: String,
    val bio: String,
    val city: String,
    val photoUri: String?,
    val privateEmail: String,
    val privatePhone: String
)

data class ProfileEditorUiState(
    val isOwnerProfile: Boolean = true,
    val profileId: Long = UserProfileEntity.OWNER_PROFILE_ID,
    val memberSinceLabel: String = "2023",
    val displayName: String = "",
    val hostType: String = HostTypeOptions.INDIVIDUAL,
    val bio: String = "",
    val city: String = "",
    val photoUri: String? = null,
    val privateEmail: String = "",
    val privatePhone: String = "",
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    private val initialSnapshot: ProfileEditorSnapshot? = null
) {
    val hasUnsavedChanges: Boolean
        get() {
            val snap = initialSnapshot ?: return false
            return displayName.trim() != snap.displayName.trim() ||
                hostType != snap.hostType ||
                bio.trim() != snap.bio.trim() ||
                city.trim() != snap.city.trim() ||
                photoUri != snap.photoUri ||
                privateEmail.trim() != snap.privateEmail.trim() ||
                privatePhone.trim() != snap.privatePhone.trim()
        }

    companion object {
        fun fromProfile(profile: UserProfileEntity): ProfileEditorUiState {
            val isOwner = profile.profileRole == ProfileRole.OWNER
            val resolvedHostType = if (isOwner) {
                profile.hostType.ifBlank { HostTypeOptions.INDIVIDUAL }
            } else {
                ""
            }
            val snapshot = ProfileEditorSnapshot(
                displayName = profile.displayName,
                hostType = resolvedHostType,
                bio = profile.bio,
                city = profile.city,
                photoUri = profile.photoUri,
                privateEmail = profile.privateEmail,
                privatePhone = profile.privatePhone
            )
            return ProfileEditorUiState(
                isOwnerProfile = isOwner,
                profileId = profile.id,
                memberSinceLabel = profile.memberSinceLabel,
                displayName = profile.displayName,
                hostType = resolvedHostType,
                bio = profile.bio,
                city = profile.city,
                photoUri = profile.photoUri,
                privateEmail = profile.privateEmail,
                privatePhone = profile.privatePhone,
                errorMessage = null,
                isSaving = false,
                initialSnapshot = snapshot
            )
        }
    }
}

fun defaultOwnerProfile(): UserProfileEntity = UserProfileEntity(
    id = UserProfileEntity.OWNER_PROFILE_ID,
    profileRole = ProfileRole.OWNER,
    displayName = "Meridian Hospitality Group",
    hostType = HostTypeOptions.BUSINESS,
    bio = "Independent San Francisco venue group curating architectural event halls, sunlit lofts, and full-service banquet spaces for weddings, launches, and summits.",
    city = "San Francisco, CA",
    photoUri = null,
    memberSinceLabel = "2023",
    privateEmail = "maya.lin@venueops.com",
    privatePhone = "+1 415 890 2311"
)

fun defaultCustomerProfile(): UserProfileEntity = UserProfileEntity(
    id = UserProfileEntity.CUSTOMER_PROFILE_ID,
    profileRole = ProfileRole.CUSTOMER,
    displayName = "Alex Rivera",
    hostType = "",
    bio = "Event organizer hosting community showcases, corporate workshops, and private celebrations across the Bay Area.",
    city = "San Francisco, CA",
    photoUri = null,
    memberSinceLabel = "2025",
    privateEmail = "alex.rivera@example.com",
    privatePhone = "+1 415 555 0148"
)

class ProfileViewModel(
    private val userProfileRepository: UserProfileRepository,
    private val spaceRepository: EventSpaceRepository,
    private val bookingRepository: BookingRepository
) : ViewModel() {

    val overviewUiState: StateFlow<ProfileOverviewUiState> = combine(
        userProfileRepository.observeOwnerProfile(),
        userProfileRepository.observeCustomerProfile(),
        spaceRepository.allSpaces,
        bookingRepository.observeAllBookings()
    ) { owner, customer, spaces, bookings ->
        val activeSpaces = spaces.filter { !it.isDisabled }
        val completedCount = bookings.count { it.status == ConfirmedBookingStatus.COMPLETED }
        val confirmedCount = bookings.count {
            it.status == ConfirmedBookingStatus.PAID ||
                it.status == ConfirmedBookingStatus.RESERVED ||
                it.status == ConfirmedBookingStatus.COMPLETED
        }
        val resolvedCustomer = customer ?: defaultCustomerProfile()
        ProfileOverviewUiState(
            ownerProfile = owner ?: defaultOwnerProfile(),
            customerProfile = resolvedCustomer,
            isVenueManagementEnabled = resolvedCustomer.isVenueManagementEnabled,
            ownerActiveSpaces = activeSpaces,
            ownerCompletedBookingsCount = completedCount,
            ownerConfirmedBookingsCount = confirmedCount,
            customerConfirmedBookingsCount = confirmedCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileOverviewUiState()
    )

    private val _editorUiState = MutableStateFlow(ProfileEditorUiState.fromProfile(defaultOwnerProfile()))
    val editorUiState: StateFlow<ProfileEditorUiState> = _editorUiState.asStateFlow()

    fun startEditProfile(isOwnerProfile: Boolean) {
        val current = if (isOwnerProfile) {
            overviewUiState.value.ownerProfile
        } else {
            overviewUiState.value.customerProfile
        }
        _editorUiState.value = ProfileEditorUiState.fromProfile(current)
    }

    fun updateDisplayName(value: String) {
        _editorUiState.value = _editorUiState.value.copy(displayName = value, errorMessage = null)
    }

    fun updateHostType(value: String) {
        _editorUiState.value = _editorUiState.value.copy(hostType = value, errorMessage = null)
    }

    fun updateBio(value: String) {
        _editorUiState.value = _editorUiState.value.copy(bio = value, errorMessage = null)
    }

    fun updateCity(value: String) {
        _editorUiState.value = _editorUiState.value.copy(city = value, errorMessage = null)
    }

    fun updatePhotoUri(uri: String?) {
        _editorUiState.value = _editorUiState.value.copy(photoUri = uri, errorMessage = null)
    }

    fun updatePrivateEmail(value: String) {
        _editorUiState.value = _editorUiState.value.copy(privateEmail = value, errorMessage = null)
    }

    fun updatePrivatePhone(value: String) {
        _editorUiState.value = _editorUiState.value.copy(privatePhone = value, errorMessage = null)
    }

    fun setVenueManagementEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val existing = userProfileRepository.getCustomerProfileOnce()
            if (existing == null) {
                userProfileRepository.saveProfile(
                    defaultCustomerProfile().copy(isVenueManagementEnabled = enabled)
                )
            } else {
                userProfileRepository.setVenueManagementEnabled(enabled)
            }
        }
    }

    fun saveProfile(onSaved: (String) -> Unit) {
        val state = _editorUiState.value
        val trimmedName = state.displayName.trim()
        val trimmedEmail = state.privateEmail.trim()
        val trimmedPhone = state.privatePhone.trim()

        if (trimmedName.isEmpty()) {
            _editorUiState.value = state.copy(
                errorMessage = if (state.isOwnerProfile) {
                    "Enter an Owner or Business Name."
                } else {
                    "Enter your Display Name."
                }
            )
            return
        }
        if (trimmedEmail.isNotEmpty() && !trimmedEmail.contains("@")) {
            _editorUiState.value = state.copy(errorMessage = "Enter a valid private email address.")
            return
        }

        _editorUiState.value = state.copy(isSaving = true, errorMessage = null)
        val preservedVenueMgmtFlag = if (state.isOwnerProfile) {
            overviewUiState.value.ownerProfile.isVenueManagementEnabled
        } else {
            overviewUiState.value.isVenueManagementEnabled
        }
        val updatedEntity = UserProfileEntity(
            id = state.profileId,
            profileRole = if (state.isOwnerProfile) ProfileRole.OWNER else ProfileRole.CUSTOMER,
            displayName = trimmedName,
            hostType = if (state.isOwnerProfile) {
                state.hostType.ifBlank { HostTypeOptions.INDIVIDUAL }
            } else {
                ""
            },
            bio = state.bio.trim(),
            city = state.city.trim(),
            photoUri = state.photoUri,
            memberSinceLabel = state.memberSinceLabel.ifBlank { "2025" },
            privateEmail = trimmedEmail,
            privatePhone = trimmedPhone,
            isVenueManagementEnabled = preservedVenueMgmtFlag,
            updatedAt = System.currentTimeMillis()
        )

        viewModelScope.launch {
            userProfileRepository.saveProfile(updatedEntity)
            _editorUiState.value = ProfileEditorUiState.fromProfile(updatedEntity)
            onSaved(
                if (state.isOwnerProfile) {
                    "Owner profile updated."
                } else {
                    "Profile updated."
                }
            )
        }
    }
}
