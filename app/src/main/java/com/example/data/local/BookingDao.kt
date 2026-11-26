package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.BookingLifecycleEventEntity
import com.example.data.model.ConfirmedBookingEntity
import com.example.data.model.ConfirmedBookingFullDetails
import com.example.data.model.UnusabilityClaimEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookingDao {

    @Query("SELECT * FROM confirmed_bookings ORDER BY updatedAt DESC")
    fun observeAllBookings(): Flow<List<ConfirmedBookingEntity>>

    @Transaction
    @Query("SELECT * FROM confirmed_bookings WHERE id = :bookingId LIMIT 1")
    fun observeBookingFullDetails(bookingId: Long): Flow<ConfirmedBookingFullDetails?>

    @Query("SELECT * FROM confirmed_bookings WHERE proposalId = :proposalId LIMIT 1")
    suspend fun getBookingByProposalId(proposalId: Long): ConfirmedBookingEntity?

    @Query("SELECT COUNT(*) FROM confirmed_bookings")
    suspend fun countBookings(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBooking(booking: ConfirmedBookingEntity): Long

    @Update
    suspend fun updateBooking(booking: ConfirmedBookingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLifecycleEvent(event: BookingLifecycleEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClaim(claim: UnusabilityClaimEntity): Long

    @Update
    suspend fun updateClaim(claim: UnusabilityClaimEntity)

    @Transaction
    suspend fun createBookingWithInitialEvent(
        booking: ConfirmedBookingEntity,
        initialEvent: BookingLifecycleEventEntity
    ): Long {
        val existing = getBookingByProposalId(booking.proposalId)
        if (existing != null) return existing.id
        val newId = insertBooking(booking)
        if (newId > 0L) {
            insertLifecycleEvent(initialEvent.copy(bookingId = newId))
        }
        return newId
    }

    @Transaction
    suspend fun updateBookingAndLogEvent(
        updatedBooking: ConfirmedBookingEntity,
        event: BookingLifecycleEventEntity
    ) {
        updateBooking(updatedBooking)
        insertLifecycleEvent(event.copy(bookingId = updatedBooking.id))
    }

    @Transaction
    suspend fun submitClaimAndUpdateBooking(
        updatedBooking: ConfirmedBookingEntity,
        claim: UnusabilityClaimEntity,
        event: BookingLifecycleEventEntity
    ) {
        updateBooking(updatedBooking)
        insertClaim(claim.copy(bookingId = updatedBooking.id))
        insertLifecycleEvent(event.copy(bookingId = updatedBooking.id))
    }

    @Transaction
    suspend fun resolveClaimAndUpdateBooking(
        updatedBooking: ConfirmedBookingEntity,
        updatedClaim: UnusabilityClaimEntity,
        event: BookingLifecycleEventEntity
    ) {
        updateBooking(updatedBooking)
        updateClaim(updatedClaim)
        insertLifecycleEvent(event.copy(bookingId = updatedBooking.id))
    }

    @Query("UPDATE confirmed_bookings SET ownerContactSharingEnabled = :enabled, updatedAt = :updatedAt WHERE proposalId = :proposalId")
    suspend fun updateOwnerContactSharingByProposal(
        proposalId: Long,
        enabled: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE confirmed_bookings SET customerContactSharingEnabled = :enabled, updatedAt = :updatedAt WHERE proposalId = :proposalId")
    suspend fun updateCustomerContactSharingByProposal(
        proposalId: Long,
        enabled: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE confirmed_bookings SET ownerContactName = :name, ownerContactEmail = :email, ownerContactPhone = :phone, updatedAt = :updatedAt " +
            "WHERE proposalId = :proposalId"
    )
    suspend fun updateOwnerContactDetailsByProposal(
        proposalId: Long,
        name: String,
        email: String,
        phone: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE confirmed_bookings SET bidderName = :name, bidderEmail = :email, bidderPhone = :phone, updatedAt = :updatedAt " +
            "WHERE proposalId = :proposalId"
    )
    suspend fun updateCustomerContactDetailsByProposal(
        proposalId: Long,
        name: String,
        email: String,
        phone: String,
        updatedAt: Long = System.currentTimeMillis()
    )
}
