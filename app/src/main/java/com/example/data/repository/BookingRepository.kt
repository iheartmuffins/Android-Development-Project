package com.example.data.repository

import com.example.data.local.BookingDao
import com.example.data.model.BookingLifecycleEventEntity
import com.example.data.model.ConfirmedBookingEntity
import com.example.data.model.ConfirmedBookingFullDetails
import com.example.data.model.UnusabilityClaimEntity
import kotlinx.coroutines.flow.Flow

class BookingRepository(private val bookingDao: BookingDao) {

    fun observeAllBookings(): Flow<List<ConfirmedBookingEntity>> {
        return bookingDao.observeAllBookings()
    }

    fun observeBookingFullDetails(bookingId: Long): Flow<ConfirmedBookingFullDetails?> {
        return bookingDao.observeBookingFullDetails(bookingId)
    }

    suspend fun getBookingByProposalId(proposalId: Long): ConfirmedBookingEntity? {
        return bookingDao.getBookingByProposalId(proposalId)
    }

    suspend fun createBookingWithInitialEvent(
        booking: ConfirmedBookingEntity,
        initialEvent: BookingLifecycleEventEntity
    ): Long {
        return bookingDao.createBookingWithInitialEvent(booking, initialEvent)
    }

    suspend fun updateBookingAndLogEvent(
        updatedBooking: ConfirmedBookingEntity,
        event: BookingLifecycleEventEntity
    ) {
        bookingDao.updateBookingAndLogEvent(updatedBooking, event)
    }

    suspend fun submitClaimAndUpdateBooking(
        updatedBooking: ConfirmedBookingEntity,
        claim: UnusabilityClaimEntity,
        event: BookingLifecycleEventEntity
    ) {
        bookingDao.submitClaimAndUpdateBooking(updatedBooking, claim, event)
    }

    suspend fun resolveClaimAndUpdateBooking(
        updatedBooking: ConfirmedBookingEntity,
        updatedClaim: UnusabilityClaimEntity,
        event: BookingLifecycleEventEntity
    ) {
        bookingDao.resolveClaimAndUpdateBooking(updatedBooking, updatedClaim, event)
    }

    suspend fun updateOwnerContactSharingByProposal(proposalId: Long, enabled: Boolean) {
        bookingDao.updateOwnerContactSharingByProposal(proposalId = proposalId, enabled = enabled)
    }

    suspend fun updateCustomerContactSharingByProposal(proposalId: Long, enabled: Boolean) {
        bookingDao.updateCustomerContactSharingByProposal(proposalId = proposalId, enabled = enabled)
    }

    suspend fun updateOwnerContactDetailsByProposal(proposalId: Long, name: String, email: String, phone: String) {
        bookingDao.updateOwnerContactDetailsByProposal(
            proposalId = proposalId,
            name = name.trim(),
            email = email.trim(),
            phone = phone.trim()
        )
    }

    suspend fun updateCustomerContactDetailsByProposal(proposalId: Long, name: String, email: String, phone: String) {
        bookingDao.updateCustomerContactDetailsByProposal(
            proposalId = proposalId,
            name = name.trim(),
            email = email.trim(),
            phone = phone.trim()
        )
    }
}
