package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.model.AuthSessionEntity
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BookingLifecycleEventEntity
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.ConfirmedBookingEntity
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationHistoryEventEntity
import com.example.data.model.SlotOverrideEntity
import com.example.data.model.TeamActivityLogEntity
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamRoleEntity
import com.example.data.model.UnusabilityClaimEntity
import com.example.data.model.UserProfileEntity

@Database(
    entities = [
        EventSpaceEntity::class,
        DateOverrideEntity::class,
        SlotOverrideEntity::class,
        BidProposalEntity::class,
        BidPeriodEntity::class,
        NegotiationHistoryEventEntity::class,
        ConfirmedBookingEntity::class,
        BookingLifecycleEventEntity::class,
        UnusabilityClaimEntity::class,
        TeamRoleEntity::class,
        TeamMemberEntity::class,
        TeamActivityLogEntity::class,
        UserProfileEntity::class,
        AuthSessionEntity::class,
        CatalogueItemEntity::class
    ],
    version = 21,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun eventSpaceDao(): EventSpaceDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun bidDao(): BidDao
    abstract fun bookingDao(): BookingDao
    abstract fun roleManagementDao(): RoleManagementDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun catalogueDao(): CatalogueDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "venue_ops_database"
                ).fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
