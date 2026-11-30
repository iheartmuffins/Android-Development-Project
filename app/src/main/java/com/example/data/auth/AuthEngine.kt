package com.example.data.auth

import com.example.data.model.AuthAccountType
import com.example.data.model.ProfileRole
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.UserProfileEntity
import com.example.data.roles.RolePermissionEngine
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class DemoLoginCredentials(
    val accountType: String,
    val label: String,
    val email: String,
    val password: String,
    val ownerCode: String = ""
)

sealed class AuthAttemptResult {
    data class Success(
        val accountType: String,
        val email: String,
        val displayName: String,
        val teamMemberId: Long? = null
    ) : AuthAttemptResult()

    data class Error(val message: String) : AuthAttemptResult()
}

/**
 * Pure JVM authentication & validation engine supporting VenueBay's 3-role Login
 * (Customer, Owner, Team Member with Owner ID) and 2-role Sign Up (Customer, Owner only).
 */
object AuthEngine {

    private const val PBKDF2_PREFIX = "pbkdf2$"
    private const val PBKDF2_ITERATIONS = 10_000
    private const val PBKDF2_KEY_BITS = 256
    private val secureRandom = SecureRandom()

    fun generateOwnerCode(): String {
        val number = 1000 + secureRandom.nextInt(9000)
        return "VB-$number"
    }

    fun normalizeOwnerCode(raw: String): String = raw.trim().uppercase()

    fun hashPasswordSecure(rawPassword: String): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        val derived = derivePbkdf2(rawPassword, salt)
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val hashB64 = Base64.getEncoder().encodeToString(derived)
        return "$PBKDF2_PREFIX$saltB64$$hashB64"
    }

    fun verifyPassword(rawPassword: String, storedHash: String): Boolean {
        if (storedHash.isBlank() || rawPassword.isEmpty()) return false
        return if (storedHash.startsWith(PBKDF2_PREFIX)) {
            val parts = storedHash.removePrefix(PBKDF2_PREFIX).split("$")
            if (parts.size != 2) return false
            try {
                val salt = Base64.getDecoder().decode(parts[0])
                val expected = Base64.getDecoder().decode(parts[1])
                val actual = derivePbkdf2(rawPassword, salt)
                MessageDigest.isEqual(actual, expected)
            } catch (_: Exception) {
                false
            }
        } else {
            val candidate = RolePermissionEngine.hashPassword(rawPassword)
            MessageDigest.isEqual(
                candidate.toByteArray(Charsets.UTF_8),
                storedHash.toByteArray(Charsets.UTF_8)
            )
        }
    }

    private fun derivePbkdf2(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        if (trimmed.isBlank()) return false
        val atIndex = trimmed.indexOf('@')
        if (atIndex <= 0 || atIndex != trimmed.lastIndexOf('@')) return false
        val domain = trimmed.substring(atIndex + 1)
        return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.')
    }

    fun validateLogin(email: String, password: String): String? {
        if (!isValidEmail(email)) return "Enter a valid email address."
        if (password.isBlank()) return "Enter your password."
        return null
    }

    fun validateTeamMemberLogin(ownerCode: String, email: String, password: String): String? {
        if (normalizeOwnerCode(ownerCode).isBlank()) return "Enter the Owner ID provided by your venue owner."
        return validateLogin(email, password)
    }

    fun validateSignUp(
        accountType: String,
        fullName: String,
        email: String,
        phone: String,
        city: String = "",
        password: String,
        confirmPassword: String
    ): String? {
        if (accountType == AuthAccountType.TEAM_MEMBER) {
            return "Team member accounts are created by a venue owner inside Role Management."
        }
        if (accountType != AuthAccountType.CUSTOMER && accountType != AuthAccountType.OWNER) {
            return "Select Customer or Owner to sign up."
        }
        if (fullName.trim().isBlank()) {
            return if (accountType == AuthAccountType.OWNER) {
                "Enter your owner or business name."
            } else {
                "Enter your full name."
            }
        }
        if (!isValidEmail(email)) {
            return "Enter a valid email address."
        }
        if (phone.count { it.isDigit() } < 6) {
            return "Enter a valid phone number."
        }
        if (accountType == AuthAccountType.OWNER && city.trim().isBlank()) {
            return "Enter your primary location or city."
        }
        if (password.length < 6) {
            return "Password must be at least 6 characters."
        }
        if (password != confirmPassword) {
            return "Passwords do not match."
        }
        return null
    }

    fun validateChangePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        storedHash: String
    ): String? {
        if (currentPassword.isBlank()) {
            return "Enter your current password."
        }
        if (storedHash.isNotBlank() && !verifyPassword(currentPassword, storedHash)) {
            return "Current password is incorrect."
        }
        if (newPassword.length < 6) {
            return "New password must be at least 6 characters."
        }
        if (newPassword == currentPassword) {
            return "New password must be different from your current password."
        }
        if (newPassword != confirmPassword) {
            return "New passwords do not match."
        }
        return null
    }

    fun authenticateProfile(
        profiles: List<UserProfileEntity>,
        accountType: String,
        email: String,
        password: String
    ): AuthAttemptResult {
        val validationError = validateLogin(email, password)
        if (validationError != null) return AuthAttemptResult.Error(validationError)

        val expectedRole = when (accountType) {
            AuthAccountType.CUSTOMER -> ProfileRole.CUSTOMER
            AuthAccountType.OWNER -> ProfileRole.OWNER
            else -> return AuthAttemptResult.Error("Invalid account type.")
        }

        val normalizedEmail = email.trim().lowercase()
        val matched = profiles.firstOrNull {
            it.profileRole == expectedRole && it.privateEmail.trim().lowercase() == normalizedEmail
        } ?: return AuthAttemptResult.Error("Invalid email or password.")

        if (!verifyPassword(password, matched.passwordHash)) {
            return AuthAttemptResult.Error("Invalid email or password.")
        }

        return AuthAttemptResult.Success(
            accountType = accountType,
            email = matched.privateEmail.trim(),
            displayName = matched.displayName
        )
    }

    fun authenticateTeamMember(
        members: List<TeamMemberEntity>,
        ownerCode: String,
        email: String,
        password: String,
        activeOwnerCode: String = ""
    ): AuthAttemptResult {
        val validationError = validateTeamMemberLogin(ownerCode, email, password)
        if (validationError != null) return AuthAttemptResult.Error(validationError)

        val normalizedInputCode = normalizeOwnerCode(ownerCode)
        val normalizedFallbackCode = normalizeOwnerCode(activeOwnerCode)
        val normalizedEmail = email.trim().lowercase()

        val matched = members.firstOrNull { member ->
            val memberCode = normalizeOwnerCode(member.ownerCode).ifBlank { normalizedFallbackCode }
            member.email.trim().lowercase() == normalizedEmail &&
                memberCode.isNotBlank() &&
                memberCode == normalizedInputCode
        } ?: return AuthAttemptResult.Error("Invalid Owner ID, email, or password.")

        if (!verifyPassword(password, matched.passwordHash)) {
            return AuthAttemptResult.Error("Invalid Owner ID, email, or password.")
        }

        if (matched.status != TeamMemberStatus.ACTIVE) {
            return AuthAttemptResult.Error("This team member account is currently disabled. Contact your venue owner.")
        }

        return AuthAttemptResult.Success(
            accountType = AuthAccountType.TEAM_MEMBER,
            email = matched.email.trim(),
            displayName = matched.fullName,
            teamMemberId = matched.id
        )
    }

    /**
     * Checks whether an active signed-in Team Member session must be terminated immediately
     * because the member account was disabled or permanently deleted by the venue owner.
     */
    fun evaluateTeamMemberSessionRevocation(
        isSignedIn: Boolean,
        accountType: String,
        member: TeamMemberEntity?
    ): String? {
        if (!isSignedIn || accountType != AuthAccountType.TEAM_MEMBER) return null
        return when {
            member == null ->
                "Your team member account was removed by the venue owner. You have been signed out."
            member.status != TeamMemberStatus.ACTIVE ->
                "Your team member account has been disabled by the venue owner. You have been signed out."
            else -> null
        }
    }

    /**
     * Determines whether the active session belongs to the owner of the listing and therefore
     * must be prevented from placing bids on it (self-bidding guard).
     */
    fun isSelfOwnedListing(
        isSignedIn: Boolean,
        accountType: String,
        sessionEmail: String,
        ownerEmail: String
    ): Boolean {
        if (!isSignedIn) return false
        if (accountType == AuthAccountType.OWNER || accountType == AuthAccountType.TEAM_MEMBER) {
            return true
        }
        val normalizedSession = sessionEmail.trim().lowercase()
        val normalizedOwner = ownerEmail.trim().lowercase()
        return normalizedSession.isNotEmpty() && normalizedSession == normalizedOwner
    }

    fun demoCredentialsFor(accountType: String): DemoLoginCredentials = when (accountType) {
        AuthAccountType.OWNER -> DemoLoginCredentials(
            accountType = AuthAccountType.OWNER,
            label = "Demo Owner",
            email = "maya.lin@venuebay.com",
            password = "VenueBay#101"
        )
        AuthAccountType.TEAM_MEMBER -> DemoLoginCredentials(
            accountType = AuthAccountType.TEAM_MEMBER,
            label = "Demo Team Member (Devon Brooks)",
            email = "devon.brooks@venuebay.com",
            password = "VenueBay#202",
            ownerCode = UserProfileEntity.DEMO_OWNER_CODE
        )
        else -> DemoLoginCredentials(
            accountType = AuthAccountType.CUSTOMER,
            label = "Demo Customer (Alex Rivera)",
            email = "alex.rivera@example.com",
            password = "VenueBay#101"
        )
    }
}
