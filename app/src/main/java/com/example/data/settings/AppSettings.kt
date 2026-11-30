package com.example.data.settings

import android.content.Context
import com.example.ui.customer.MarketplaceSortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark")
}

data class SlotDurationPreset(
    val id: String,
    val label: String,
    val amount: Int,
    val unit: String // "MINUTES" or "HOURS"
)

object AppSettingsDefaults {
    val CURRENCY_OPTIONS: List<String> = listOf("USD", "EUR", "GBP", "CAD", "AUD")

    val SLOT_DURATION_PRESETS: List<SlotDurationPreset> = listOf(
        SlotDurationPreset("30_MIN", "30 min", 30, "MINUTES"),
        SlotDurationPreset("60_MIN", "60 min", 60, "MINUTES"),
        SlotDurationPreset("90_MIN", "90 min", 90, "MINUTES"),
        SlotDurationPreset("2_HOURS", "2 hours", 2, "HOURS"),
        SlotDurationPreset("4_HOURS", "4 hours", 4, "HOURS")
    )

    fun presetFor(amount: Int, unit: String): SlotDurationPreset {
        return SLOT_DURATION_PRESETS.firstOrNull {
            it.amount == amount && it.unit.equals(unit, ignoreCase = true)
        } ?: SLOT_DURATION_PRESETS[1] // 60 min
    }
}

/**
 * Persistent application preferences strictly scoped to features already implemented in VenueBay:
 * - Device aesthetic: AppThemeMode (shared across Customer, Owner, and Team Member)
 * - Customer preferences: default Explore sort order + default Contact Information sharing on new bids
 * - Owner preferences: Create Event Space defaults (currency, slot duration, bidding mode) + default Owner Contact Information sharing
 */
data class AppSettingsState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val customerDefaultSort: MarketplaceSortOption = MarketplaceSortOption.RECOMMENDED,
    val customerAutoShareContact: Boolean = false,
    val ownerDefaultCurrency: String = "USD",
    val ownerDefaultSlotDurationAmount: Int = 60,
    val ownerDefaultSlotDurationUnit: String = "MINUTES",
    val ownerDefaultBiddingEnabled: Boolean = true,
    val ownerAutoShareContact: Boolean = false
) {
    val ownerSlotPreset: SlotDurationPreset
        get() = AppSettingsDefaults.presetFor(ownerDefaultSlotDurationAmount, ownerDefaultSlotDurationUnit)
}

class SettingsRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettingsState> = _settings.asStateFlow()

    fun updateThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun updateCustomerDefaultSort(sortOption: MarketplaceSortOption) {
        prefs.edit().putString(KEY_CUSTOMER_DEFAULT_SORT, sortOption.name).apply()
        _settings.value = _settings.value.copy(customerDefaultSort = sortOption)
    }

    fun updateCustomerAutoShareContact(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CUSTOMER_AUTO_SHARE_CONTACT, enabled).apply()
        _settings.value = _settings.value.copy(customerAutoShareContact = enabled)
    }

    fun updateOwnerDefaultCurrency(currency: String) {
        val clean = currency.trim().uppercase().ifBlank { "USD" }
        prefs.edit().putString(KEY_OWNER_DEFAULT_CURRENCY, clean).apply()
        _settings.value = _settings.value.copy(ownerDefaultCurrency = clean)
    }

    fun updateOwnerDefaultSlotPreset(preset: SlotDurationPreset) {
        prefs.edit()
            .putInt(KEY_OWNER_DEFAULT_SLOT_AMOUNT, preset.amount)
            .putString(KEY_OWNER_DEFAULT_SLOT_UNIT, preset.unit)
            .apply()
        _settings.value = _settings.value.copy(
            ownerDefaultSlotDurationAmount = preset.amount,
            ownerDefaultSlotDurationUnit = preset.unit
        )
    }

    fun updateOwnerDefaultBiddingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OWNER_DEFAULT_BIDDING_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(ownerDefaultBiddingEnabled = enabled)
    }

    fun updateOwnerAutoShareContact(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OWNER_AUTO_SHARE_CONTACT, enabled).apply()
        _settings.value = _settings.value.copy(ownerAutoShareContact = enabled)
    }

    private fun loadSettings(): AppSettingsState {
        val themeName = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
        val themeMode = AppThemeMode.entries.firstOrNull { it.name == themeName } ?: AppThemeMode.SYSTEM

        val sortName = prefs.getString(KEY_CUSTOMER_DEFAULT_SORT, MarketplaceSortOption.RECOMMENDED.name)
        val sortOption = MarketplaceSortOption.entries.firstOrNull { it.name == sortName }
            ?: MarketplaceSortOption.RECOMMENDED

        val currency = prefs.getString(KEY_OWNER_DEFAULT_CURRENCY, "USD")
            ?.takeIf { it in AppSettingsDefaults.CURRENCY_OPTIONS } ?: "USD"
        val slotAmount = prefs.getInt(KEY_OWNER_DEFAULT_SLOT_AMOUNT, 60).coerceAtLeast(1)
        val slotUnit = prefs.getString(KEY_OWNER_DEFAULT_SLOT_UNIT, "MINUTES")
            ?.takeIf { it == "MINUTES" || it == "HOURS" } ?: "MINUTES"

        return AppSettingsState(
            themeMode = themeMode,
            customerDefaultSort = sortOption,
            customerAutoShareContact = prefs.getBoolean(KEY_CUSTOMER_AUTO_SHARE_CONTACT, false),
            ownerDefaultCurrency = currency,
            ownerDefaultSlotDurationAmount = slotAmount,
            ownerDefaultSlotDurationUnit = slotUnit,
            ownerDefaultBiddingEnabled = prefs.getBoolean(KEY_OWNER_DEFAULT_BIDDING_ENABLED, true),
            ownerAutoShareContact = prefs.getBoolean(KEY_OWNER_AUTO_SHARE_CONTACT, false)
        )
    }

    companion object {
        private const val PREFS_NAME = "venuebay_app_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_CUSTOMER_DEFAULT_SORT = "customer_default_sort"
        private const val KEY_CUSTOMER_AUTO_SHARE_CONTACT = "customer_auto_share_contact"
        private const val KEY_OWNER_DEFAULT_CURRENCY = "owner_default_currency"
        private const val KEY_OWNER_DEFAULT_SLOT_AMOUNT = "owner_default_slot_amount"
        private const val KEY_OWNER_DEFAULT_SLOT_UNIT = "owner_default_slot_unit"
        private const val KEY_OWNER_DEFAULT_BIDDING_ENABLED = "owner_default_bidding_enabled"
        private const val KEY_OWNER_AUTO_SHARE_CONTACT = "owner_auto_share_contact"
    }
}
