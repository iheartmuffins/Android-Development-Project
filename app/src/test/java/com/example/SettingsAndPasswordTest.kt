package com.example

import com.example.data.auth.AuthEngine
import com.example.data.settings.AppSettingsDefaults
import com.example.data.settings.AppSettingsState
import com.example.data.settings.AppThemeMode
import com.example.ui.customer.MarketplaceSortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsAndPasswordTest {

    @Test
    fun validateChangePassword_rejectsIncorrectCurrentPassword() {
        val storedHash = AuthEngine.hashPasswordSecure("VenueBay#101")
        val error = AuthEngine.validateChangePassword(
            currentPassword = "WrongPassword#1",
            newPassword = "NewSecurePassword#2",
            confirmPassword = "NewSecurePassword#2",
            storedHash = storedHash
        )
        assertNotNull(error)
        assertTrue(error!!.contains("incorrect", ignoreCase = true))
    }

    @Test
    fun validateChangePassword_rejectsShortNewPasswordAndMismatchAndSamePassword() {
        val storedHash = AuthEngine.hashPasswordSecure("VenueBay#101")

        val tooShort = AuthEngine.validateChangePassword(
            currentPassword = "VenueBay#101",
            newPassword = "123",
            confirmPassword = "123",
            storedHash = storedHash
        )
        assertNotNull(tooShort)

        val sameAsCurrent = AuthEngine.validateChangePassword(
            currentPassword = "VenueBay#101",
            newPassword = "VenueBay#101",
            confirmPassword = "VenueBay#101",
            storedHash = storedHash
        )
        assertNotNull(sameAsCurrent)

        val mismatch = AuthEngine.validateChangePassword(
            currentPassword = "VenueBay#101",
            newPassword = "NewSecurePassword#2",
            confirmPassword = "DifferentPassword#3",
            storedHash = storedHash
        )
        assertNotNull(mismatch)
    }

    @Test
    fun validateChangePassword_succeedsAndNewHashVerifies() {
        val originalHash = AuthEngine.hashPasswordSecure("VenueBay#101")
        val error = AuthEngine.validateChangePassword(
            currentPassword = "VenueBay#101",
            newPassword = "UpdatedPassword#9",
            confirmPassword = "UpdatedPassword#9",
            storedHash = originalHash
        )
        assertNull(error)

        val updatedHash = AuthEngine.hashPasswordSecure("UpdatedPassword#9")
        assertTrue(AuthEngine.verifyPassword("UpdatedPassword#9", updatedHash))
        assertFalse(AuthEngine.verifyPassword("VenueBay#101", updatedHash))
    }

    @Test
    fun appSettingsDefaults_resolvesAllSlotPresetsAndFallbacks() {
        assertEquals("30_MIN", AppSettingsDefaults.presetFor(30, "MINUTES").id)
        assertEquals("60_MIN", AppSettingsDefaults.presetFor(60, "minutes").id)
        assertEquals("90_MIN", AppSettingsDefaults.presetFor(90, "MINUTES").id)
        assertEquals("2_HOURS", AppSettingsDefaults.presetFor(2, "HOURS").id)
        assertEquals("4_HOURS", AppSettingsDefaults.presetFor(4, "hours").id)

        // Unknown values gracefully fall back to 60 min
        assertEquals("60_MIN", AppSettingsDefaults.presetFor(15, "MINUTES").id)
    }

    @Test
    fun appSettingsState_hasExpectedInitialDefaults() {
        val defaults = AppSettingsState()
        assertEquals(AppThemeMode.SYSTEM, defaults.themeMode)
        assertEquals(MarketplaceSortOption.RECOMMENDED, defaults.customerDefaultSort)
        assertFalse(defaults.customerAutoShareContact)
        assertEquals("USD", defaults.ownerDefaultCurrency)
        assertEquals(60, defaults.ownerDefaultSlotDurationAmount)
        assertEquals("MINUTES", defaults.ownerDefaultSlotDurationUnit)
        assertTrue(defaults.ownerDefaultBiddingEnabled)
        assertFalse(defaults.ownerAutoShareContact)
        assertEquals("60 min", defaults.ownerSlotPreset.label)
    }
}
