package com.example.data.repository

import com.example.data.local.BidDao
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalFullDetails
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.NegotiationHistoryEventEntity
import kotlinx.coroutines.flow.Flow

class BidRepository(private val bidDao: BidDao) {

    fun observeAllProposalsWithPeriods(): Flow<List<BidProposalWithPeriods>> {
        return bidDao.observeAllProposalsWithPeriods()
    }

    fun observeProposalsForSpace(spaceId: Long): Flow<List<BidProposalWithPeriods>> {
        return bidDao.observeProposalsForSpace(spaceId)
    }

    fun observeProposalFullDetails(proposalId: Long): Flow<BidProposalFullDetails?> {
        return bidDao.observeProposalFullDetails(proposalId)
    }

    suspend fun submitProposal(
        proposal: BidProposalEntity,
        periods: List<BidPeriodEntity>,
        initialEvents: List<NegotiationHistoryEventEntity> = emptyList()
    ): Long {
        return bidDao.insertProposalWithPeriods(proposal, periods, initialEvents)
    }

    suspend fun commitNegotiationVersion(
        updatedProposal: BidProposalEntity,
        updatedPeriods: List<BidPeriodEntity>,
        historyEvents: List<NegotiationHistoryEventEntity>
    ) {
        bidDao.commitNegotiationVersion(updatedProposal, updatedPeriods, historyEvents)
    }

    suspend fun updateProposalAndLogEvent(
        updatedProposal: BidProposalEntity,
        event: NegotiationHistoryEventEntity
    ) {
        bidDao.updateProposalAndLogEvent(updatedProposal, event)
    }

    suspend fun resolveDueAutoRejections(nowMillis: Long = System.currentTimeMillis()): Int {
        return bidDao.resolveDueAutoRejections(nowMillis = nowMillis)
    }

    suspend fun releaseExpiredGates(nowMillis: Long = System.currentTimeMillis()): Int {
        return bidDao.releaseExpiredGates(nowMillis = nowMillis)
    }

    suspend fun updateProposalStatus(proposalId: Long, newStatus: String) {
        bidDao.updateProposalStatus(proposalId = proposalId, newStatus = newStatus)
    }

    suspend fun updateOwnerContactSharing(proposalId: Long, enabled: Boolean) {
        bidDao.updateOwnerContactSharing(proposalId = proposalId, enabled = enabled)
    }

    suspend fun updateCustomerContactSharing(proposalId: Long, enabled: Boolean) {
        bidDao.updateCustomerContactSharing(proposalId = proposalId, enabled = enabled)
    }

    suspend fun updateOwnerContactDetails(proposalId: Long, name: String, email: String, phone: String) {
        bidDao.updateOwnerContactDetails(
            proposalId = proposalId,
            name = name.trim(),
            email = email.trim(),
            phone = phone.trim()
        )
    }

    suspend fun updateCustomerContactDetails(proposalId: Long, name: String, email: String, phone: String) {
        bidDao.updateCustomerContactDetails(
            proposalId = proposalId,
            name = name.trim(),
            email = email.trim(),
            phone = phone.trim()
        )
    }
}
