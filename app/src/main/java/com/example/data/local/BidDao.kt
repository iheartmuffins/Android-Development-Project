package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalFullDetails
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.NegotiationHistoryEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BidDao {

    @Transaction
    @Query("SELECT * FROM bid_proposals ORDER BY updatedAt DESC")
    fun observeAllProposalsWithPeriods(): Flow<List<BidProposalWithPeriods>>

    @Transaction
    @Query("SELECT * FROM bid_proposals WHERE spaceId = :spaceId ORDER BY updatedAt DESC")
    fun observeProposalsForSpace(spaceId: Long): Flow<List<BidProposalWithPeriods>>

    @Transaction
    @Query("SELECT * FROM bid_proposals WHERE id = :proposalId LIMIT 1")
    fun observeProposalFullDetails(proposalId: Long): Flow<BidProposalFullDetails?>

    @Transaction
    @Query("SELECT * FROM bid_proposals WHERE id = :proposalId LIMIT 1")
    suspend fun getProposalWithPeriodsById(proposalId: Long): BidProposalWithPeriods?

    @Query("SELECT COUNT(*) FROM bid_proposals")
    suspend fun countProposals(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProposal(proposal: BidProposalEntity): Long

    @Update
    suspend fun updateProposal(proposal: BidProposalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeriods(periods: List<BidPeriodEntity>)

    @Query("DELETE FROM bid_periods WHERE proposalId = :proposalId")
    suspend fun deletePeriodsForProposal(proposalId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryEvents(events: List<NegotiationHistoryEventEntity>)

    @Transaction
    suspend fun insertProposalWithPeriods(
        proposal: BidProposalEntity,
        periods: List<BidPeriodEntity>,
        initialEvents: List<NegotiationHistoryEventEntity> = emptyList()
    ): Long {
        val proposalId = insertProposal(proposal)
        val linkedPeriods = periods.mapIndexed { idx, p ->
            p.copy(
                proposalId = proposalId,
                blockKey = p.blockKey.ifBlank { "period_${idx + 1}" }
            )
        }
        insertPeriods(linkedPeriods)
        if (initialEvents.isNotEmpty()) {
            insertHistoryEvents(initialEvents.map { it.copy(proposalId = proposalId) })
        }
        return proposalId
    }

    @Transaction
    suspend fun commitNegotiationVersion(
        updatedProposal: BidProposalEntity,
        updatedPeriods: List<BidPeriodEntity>,
        historyEvents: List<NegotiationHistoryEventEntity>
    ) {
        updateProposal(updatedProposal)
        deletePeriodsForProposal(updatedProposal.id)
        insertPeriods(updatedPeriods.map { it.copy(id = 0, proposalId = updatedProposal.id) })
        if (historyEvents.isNotEmpty()) {
            insertHistoryEvents(historyEvents.map { it.copy(proposalId = updatedProposal.id) })
        }
    }

    @Transaction
    suspend fun updateProposalAndLogEvent(
        updatedProposal: BidProposalEntity,
        event: NegotiationHistoryEventEntity
    ) {
        updateProposal(updatedProposal)
        insertHistoryEvents(listOf(event.copy(proposalId = updatedProposal.id)))
    }

    @Query(
        "UPDATE bid_proposals SET status = :rejectedStatus, updatedAt = :nowMillis " +
            "WHERE status = :pendingStatus AND autoRejectAtMillis IS NOT NULL AND autoRejectAtMillis <= :nowMillis"
    )
    suspend fun resolveDueAutoRejections(
        nowMillis: Long,
        pendingStatus: String = BidProposalStatus.PENDING_REVIEW,
        rejectedStatus: String = BidProposalStatus.AUTO_REJECTED
    ): Int

    @Query(
        "UPDATE bid_proposals SET status = :revertedStatus, gateExpiresAtMillis = NULL, updatedAt = :nowMillis " +
            "WHERE (status = :payGate OR status = :agreeGate) AND gateExpiresAtMillis IS NOT NULL AND gateExpiresAtMillis <= :nowMillis"
    )
    suspend fun releaseExpiredGates(
        nowMillis: Long,
        payGate: String = BidProposalStatus.ACCEPTED_AWAITING_PAYMENT,
        agreeGate: String = BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT,
        revertedStatus: String = BidProposalStatus.TERMS_AGREED
    ): Int

    @Query("UPDATE bid_proposals SET status = :newStatus, updatedAt = :updatedAt WHERE id = :proposalId")
    suspend fun updateProposalStatus(
        proposalId: Long,
        newStatus: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE bid_proposals SET ownerContactSharingEnabled = :enabled, updatedAt = :updatedAt WHERE id = :proposalId")
    suspend fun updateOwnerContactSharing(
        proposalId: Long,
        enabled: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE bid_proposals SET customerContactSharingEnabled = :enabled, updatedAt = :updatedAt WHERE id = :proposalId")
    suspend fun updateCustomerContactSharing(
        proposalId: Long,
        enabled: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE bid_proposals SET ownerContactName = :name, ownerContactEmail = :email, ownerContactPhone = :phone, updatedAt = :updatedAt " +
            "WHERE id = :proposalId"
    )
    suspend fun updateOwnerContactDetails(
        proposalId: Long,
        name: String,
        email: String,
        phone: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE bid_proposals SET bidderName = :name, bidderEmail = :email, bidderPhone = :phone, updatedAt = :updatedAt " +
            "WHERE id = :proposalId"
    )
    suspend fun updateCustomerContactDetails(
        proposalId: Long,
        name: String,
        email: String,
        phone: String,
        updatedAt: Long = System.currentTimeMillis()
    )
}
