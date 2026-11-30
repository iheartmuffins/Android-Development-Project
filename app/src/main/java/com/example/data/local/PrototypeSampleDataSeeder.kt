package com.example.data.local

import com.example.data.auth.AuthEngine
import com.example.data.booking.BookingPeriodSnapshot
import com.example.data.booking.BookingPolicyEngine
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.BookingLifecycleEventEntity
import com.example.data.model.BookingLifecycleEventType
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.ConfirmedBookingEntity
import com.example.data.model.ConfirmedBookingStatus
import com.example.data.model.CustomQuestionAnswerSnapshot
import com.example.data.model.CustomQuestionKind
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.NegotiationChangeJsonCodec
import com.example.data.model.NegotiationChangeKeys
import com.example.data.model.NegotiationHistoryEventEntity
import com.example.data.model.OpenAnswerType
import com.example.data.model.PayoutStageStatus
import com.example.data.model.PendingAddOnAlteration
import com.example.data.model.PeriodAddOnChangeType
import com.example.data.model.PeriodAddOnSelection
import com.example.data.model.PeriodAddOnType
import com.example.data.model.PeriodPendingChangeType
import com.example.data.model.RemovedAddOnNotice
import com.example.data.model.RoleConfigMode
import com.example.data.model.SpaceAccessScopeType
import com.example.data.model.ProfileRole
import com.example.data.model.TeamActivityCategory
import com.example.data.model.TeamActivityLogEntity
import com.example.data.model.TeamActivityScope
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRoleEntity
import com.example.data.model.UserProfileEntity
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.EventSpaceRepository
import com.example.data.roles.RoleActivityFilterEngine
import com.example.data.roles.RolePermissionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Seeds realistic sample records across Catalogue Items, Event Spaces, User Profiles, Bids,
 * Confirmed Orders, Reusable Roles, and Team Members when those tables are empty, so the Owner
 * and Customer tabs can be previewed and interacted with immediately.
 */
object PrototypeSampleDataSeeder {

    suspend fun seedAllIfEmpty(
        database: AppDatabase,
        spaceRepository: EventSpaceRepository,
        catalogueRepository: CatalogueRepository
    ) = withContext(Dispatchers.IO) {
        spaceRepository.seedInitialDataIfEmpty()
        seedProfilesIfEmpty(database.userProfileDao())

        val spaces = database.eventSpaceDao().getAllSpacesOnce()
        if (spaces.isEmpty()) return@withContext

        val ballroom = spaces.firstOrNull { it.name.contains("Ballroom", ignoreCase = true) } ?: spaces.first()
        val loft = spaces.firstOrNull { it.name.contains("Loft", ignoreCase = true) } ?: spaces.firstOrNull { it.id != ballroom.id } ?: ballroom
        val courtyard = spaces.firstOrNull { it.name.contains("Courtyard", ignoreCase = true) } ?: loft

        catalogueRepository.seedInitialFacilitiesForSpaces(
            ballroomId = ballroom.id,
            loftId = loft.id,
            courtyardId = courtyard.id
        )
        val ballroomFacilities = catalogueRepository.getItemsForSpaceOnce(ballroom.id)

        seedRolesAndMembersIfEmpty(database.roleManagementDao(), ballroom, loft)
        seedBidsAndBookingsIfEmpty(
            bidDao = database.bidDao(),
            bookingDao = database.bookingDao(),
            ballroom = ballroom,
            loft = loft,
            courtyard = courtyard,
            ballroomFacilities = ballroomFacilities
        )
    }

    private suspend fun seedProfilesIfEmpty(profileDao: UserProfileDao) {
        val now = System.currentTimeMillis()
        if (profileDao.getProfileOnce(UserProfileEntity.OWNER_PROFILE_ID) == null) {
            profileDao.upsertProfile(
                UserProfileEntity(
                    id = UserProfileEntity.OWNER_PROFILE_ID,
                    profileRole = ProfileRole.OWNER,
                    displayName = "Meridian Hospitality Group",
                    bio = "Independent San Francisco venue group curating architectural event halls, sunlit lofts, and full-service banquet spaces for weddings, launches, and summits.",
                    city = "San Francisco, CA",
                    photoUri = null,
                    memberSinceLabel = "2023",
                    privateEmail = "maya.lin@venuebay.com",
                    privatePhone = "+1 415 890 2311",
                    ownerCode = UserProfileEntity.DEMO_OWNER_CODE,
                    passwordHash = AuthEngine.hashPasswordSecure("VenueBay#101"),
                    isVenueManagementEnabled = true,
                    updatedAt = now
                )
            )
        }
        if (profileDao.getProfileOnce(UserProfileEntity.CUSTOMER_PROFILE_ID) == null) {
            profileDao.upsertProfile(
                UserProfileEntity(
                    id = UserProfileEntity.CUSTOMER_PROFILE_ID,
                    profileRole = ProfileRole.CUSTOMER,
                    displayName = "Alex Rivera",
                    bio = "Event organizer hosting community showcases, corporate workshops, and private celebrations across the Bay Area.",
                    city = "San Francisco, CA",
                    photoUri = null,
                    memberSinceLabel = "2025",
                    privateEmail = "alex.rivera@example.com",
                    privatePhone = "+1 415 555 0148",
                    ownerCode = "",
                    passwordHash = AuthEngine.hashPasswordSecure("VenueBay#101"),
                    updatedAt = now
                )
            )
        }
    }

    private suspend fun seedRolesAndMembersIfEmpty(
        roleDao: RoleManagementDao,
        ballroom: EventSpaceEntity,
        loft: EventSpaceEntity
    ) {
        val now = System.currentTimeMillis()
        val hour = 3_600_000L

        if (roleDao.countRoles() == 0) {
            val opsManagerPerms = RolePermissionEngine.enforceDependencies(
                RolePermissionEngine.sections
                    .filter { it.id in setOf("EVENT_SPACES", "DATE_MANAGEMENT", "CONFIRMED_BOOKINGS") }
                    .flatMap { it.ordinaryKeys }
                    .toSet()
            )
            val bidSpecialistPerms = RolePermissionEngine.enforceDependencies(
                setOf(
                    RolePermissionEngine.ES_VIEW,
                    RolePermissionEngine.DM_VIEW,
                    RolePermissionEngine.BM_VIEW,
                    RolePermissionEngine.BM_MANAGE,
                    RolePermissionEngine.CB_VIEW
                )
            )
            val frontDeskPerms = RolePermissionEngine.enforceDependencies(
                setOf(
                    RolePermissionEngine.ES_VIEW,
                    RolePermissionEngine.DM_VIEW,
                    RolePermissionEngine.DM_MANAGE_SLOTS,
                    RolePermissionEngine.CB_VIEW
                )
            )

            val opsRoleId = roleDao.insertRole(
                TeamRoleEntity(
                    name = "Venue Operations Manager",
                    description = "Manages event space listings, daily operating schedules, and confirmed reservations.",
                    permissionsJson = RolePermissionEngine.serializePermissions(opsManagerPerms),
                    configMode = RoleConfigMode.BASIC,
                    isActive = true,
                    createdAt = now - 72 * hour,
                    updatedAt = now - 12 * hour
                )
            )
            val bidRoleId = roleDao.insertRole(
                TeamRoleEntity(
                    name = "Bid & Pricing Specialist",
                    description = "Reviews customer bids, negotiates booking periods, and sends reservation agreements.",
                    permissionsJson = RolePermissionEngine.serializePermissions(bidSpecialistPerms),
                    configMode = RoleConfigMode.ADVANCED,
                    isActive = true,
                    createdAt = now - 48 * hour,
                    updatedAt = now - 8 * hour
                )
            )
            val deskRoleId = roleDao.insertRole(
                TeamRoleEntity(
                    name = "Front Desk Coordinator",
                    description = "Monitors daily slot inventory, toggles individual slots, and checks confirmed arrivals.",
                    permissionsJson = RolePermissionEngine.serializePermissions(frontDeskPerms),
                    configMode = RoleConfigMode.ADVANCED,
                    isActive = true,
                    createdAt = now - 24 * hour,
                    updatedAt = now - 4 * hour
                )
            )

            if (roleDao.countMembers() == 0) {
                val mayaId = roleDao.insertMember(
                    TeamMemberEntity(
                        fullName = "Maya Lin",
                        contactEmailOrPhone = "maya.lin@venuebay.com • +1 415 890 2311",
                        email = "maya.lin@venuebay.com",
                        contactNumber = "+1 415 890 2311",
                        ownerCode = UserProfileEntity.DEMO_OWNER_CODE,
                        passwordHash = AuthEngine.hashPasswordSecure("VenueBay#101"),
                        roleId = opsRoleId,
                        assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(setOf(opsRoleId)),
                        roleNameSnapshot = "Venue Operations Manager",
                        permissionsSnapshotJson = RolePermissionEngine.serializePermissions(opsManagerPerms),
                        scopeType = SpaceAccessScopeType.ALL_SPACES,
                        assignedSpaceIdsJson = "[]",
                        status = TeamMemberStatus.ACTIVE,
                        createdAt = now - 60 * hour,
                        updatedAt = now - 10 * hour
                    )
                )
                val devonId = roleDao.insertMember(
                    TeamMemberEntity(
                        fullName = "Devon Brooks",
                        contactEmailOrPhone = "devon.brooks@venuebay.com • +1 415 890 4412",
                        email = "devon.brooks@venuebay.com",
                        contactNumber = "+1 415 890 4412",
                        ownerCode = UserProfileEntity.DEMO_OWNER_CODE,
                        passwordHash = AuthEngine.hashPasswordSecure("VenueBay#202"),
                        roleId = bidRoleId,
                        assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(setOf(bidRoleId)),
                        roleNameSnapshot = "Bid & Pricing Specialist",
                        permissionsSnapshotJson = RolePermissionEngine.serializePermissions(bidSpecialistPerms),
                        scopeType = SpaceAccessScopeType.SELECTED_SPACES,
                        assignedSpaceIdsJson = RolePermissionEngine.serializeSpaceIds(setOf(ballroom.id)),
                        status = TeamMemberStatus.ACTIVE,
                        createdAt = now - 36 * hour,
                        updatedAt = now - 6 * hour
                    )
                )
                val priyaId = roleDao.insertMember(
                    TeamMemberEntity(
                        fullName = "Priya Patel",
                        contactEmailOrPhone = "priya.patel@venuebay.com • +1 415 890 7789",
                        email = "priya.patel@venuebay.com",
                        contactNumber = "+1 415 890 7789",
                        ownerCode = UserProfileEntity.DEMO_OWNER_CODE,
                        passwordHash = AuthEngine.hashPasswordSecure("VenueBay#303"),
                        roleId = deskRoleId,
                        assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(setOf(deskRoleId)),
                        roleNameSnapshot = "Front Desk Coordinator",
                        permissionsSnapshotJson = RolePermissionEngine.serializePermissions(frontDeskPerms),
                        scopeType = SpaceAccessScopeType.SELECTED_SPACES,
                        assignedSpaceIdsJson = RolePermissionEngine.serializeSpaceIds(setOf(loft.id)),
                        status = TeamMemberStatus.DISABLED,
                        createdAt = now - 14 * hour,
                        updatedAt = now - 2 * hour
                    )
                )

                if (roleDao.countActivityLogs() == 0) {
                    val day = 24 * hour
                    roleDao.insertActivityLogs(
                        listOf(
                            // --- Venue Operations Manager & Maya Lin ---
                            TeamActivityLogEntity(
                                actorMemberId = null,
                                actorName = "Account Owner",
                                roleId = opsRoleId,
                                roleNameSnapshot = "Venue Operations Manager",
                                activityScope = TeamActivityScope.ROLE_ADMIN,
                                category = TeamActivityCategory.ROLE_MANAGEMENT,
                                permissionKey = RolePermissionEngine.RM_ROLES_CREATE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_ROLES_CREATE),
                                actionTitle = "Created Role",
                                actionDetails = "Created role \"Venue Operations Manager\" with Event Spaces, Date & Schedule Management, and Confirmed Bookings permissions.",
                                targetName = "Venue Operations Manager",
                                timestamp = now - 6 * day
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = null,
                                actorName = "Account Owner",
                                roleId = opsRoleId,
                                roleNameSnapshot = "Venue Operations Manager",
                                activityScope = TeamActivityScope.ROLE_ADMIN,
                                category = TeamActivityCategory.ROLE_MANAGEMENT,
                                permissionKey = RolePermissionEngine.RM_PEOPLE_INVITE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_INVITE),
                                actionTitle = "Assigned Team Member",
                                actionDetails = "Created account for Maya Lin with All Event Spaces access.",
                                targetName = "Maya Lin",
                                timestamp = now - 5 * day
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = mayaId,
                                actorName = "Maya Lin",
                                roleId = opsRoleId,
                                roleNameSnapshot = "Venue Operations Manager",
                                activityScope = TeamActivityScope.MEMBER_ACTION,
                                category = TeamActivityCategory.EVENT_SPACES,
                                permissionKey = RolePermissionEngine.ES_EDIT,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.ES_EDIT),
                                actionTitle = "Updated Event Space Pricing",
                                actionDetails = "Adjusted evening starting rate and refund cutoff notes on ${ballroom.name}.",
                                targetName = ballroom.name,
                                timestamp = now - 3 * day
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = mayaId,
                                actorName = "Maya Lin",
                                roleId = opsRoleId,
                                roleNameSnapshot = "Venue Operations Manager",
                                activityScope = TeamActivityScope.MEMBER_ACTION,
                                category = TeamActivityCategory.DATE_MANAGEMENT,
                                permissionKey = RolePermissionEngine.DM_DAY_WINDOWS,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.DM_DAY_WINDOWS),
                                actionTitle = "Extended Operating Window",
                                actionDetails = "Extended evening hours to 22:00 for weekend gala readiness on ${ballroom.name}.",
                                targetName = ballroom.name,
                                timestamp = now - 2 * day
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = mayaId,
                                actorName = "Maya Lin",
                                roleId = opsRoleId,
                                roleNameSnapshot = "Venue Operations Manager",
                                activityScope = TeamActivityScope.MEMBER_ACTION,
                                category = TeamActivityCategory.CONFIRMED_BOOKINGS,
                                permissionKey = RolePermissionEngine.CB_MANAGE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.CB_MANAGE),
                                actionTitle = "Confirmed Stage 1 Availability",
                                actionDetails = "Verified space readiness for Sterling-Nguyen Wedding Reception.",
                                targetName = "Sterling-Nguyen Wedding Reception",
                                timestamp = now - 5 * hour
                            ),

                            // --- Bid & Pricing Specialist & Devon Brooks ---
                            TeamActivityLogEntity(
                                actorMemberId = null,
                                actorName = "Account Owner",
                                roleId = bidRoleId,
                                roleNameSnapshot = "Bid & Pricing Specialist",
                                activityScope = TeamActivityScope.ROLE_ADMIN,
                                category = TeamActivityCategory.ROLE_MANAGEMENT,
                                permissionKey = RolePermissionEngine.RM_ROLES_CREATE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_ROLES_CREATE),
                                actionTitle = "Created Role",
                                actionDetails = "Created Advanced role \"Bid & Pricing Specialist\" with 5 permissions.",
                                targetName = "Bid & Pricing Specialist",
                                timestamp = now - 4 * day
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = null,
                                actorName = "Account Owner",
                                roleId = bidRoleId,
                                roleNameSnapshot = "Bid & Pricing Specialist",
                                activityScope = TeamActivityScope.ROLE_ADMIN,
                                category = TeamActivityCategory.ROLE_MANAGEMENT,
                                permissionKey = RolePermissionEngine.RM_PEOPLE_INVITE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_INVITE),
                                actionTitle = "Assigned Team Member",
                                actionDetails = "Created account for Devon Brooks scoped to ${ballroom.name}.",
                                targetName = "Devon Brooks",
                                timestamp = now - 3 * day
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = devonId,
                                actorName = "Devon Brooks",
                                roleId = bidRoleId,
                                roleNameSnapshot = "Bid & Pricing Specialist",
                                activityScope = TeamActivityScope.MEMBER_ACTION,
                                category = TeamActivityCategory.BID_MANAGEMENT,
                                permissionKey = RolePermissionEngine.BM_MANAGE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.BM_MANAGE),
                                actionTitle = "Sent Counter-Proposal",
                                actionDetails = "Proposed updated main space rate (USD 315.00) and courtyard schedule on Indie Art Pop-Up Exhibition.",
                                targetName = "Indie Art Pop-Up Exhibition",
                                timestamp = now - 1 * day
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = devonId,
                                actorName = "Devon Brooks",
                                roleId = bidRoleId,
                                roleNameSnapshot = "Bid & Pricing Specialist",
                                activityScope = TeamActivityScope.MEMBER_ACTION,
                                category = TeamActivityCategory.BID_MANAGEMENT,
                                permissionKey = RolePermissionEngine.BM_MANAGE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.BM_MANAGE),
                                actionTitle = "Accepted Terms for Final Review",
                                actionDetails = "Marked Tech Founders Fireside Dinner terms agreed and queued Final Review.",
                                targetName = "Tech Founders Fireside Dinner",
                                timestamp = now - 6 * hour
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = devonId,
                                actorName = "Devon Brooks",
                                roleId = bidRoleId,
                                roleNameSnapshot = "Bid & Pricing Specialist",
                                activityScope = TeamActivityScope.MEMBER_ACTION,
                                category = TeamActivityCategory.BID_MANAGEMENT,
                                permissionKey = RolePermissionEngine.BM_VIEW,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.BM_VIEW),
                                actionTitle = "Reviewed Incoming Bid",
                                actionDetails = "Inspected customer proposal details and custom question answers for Autumn Charity Gala 2026.",
                                targetName = "Autumn Charity Gala 2026",
                                timestamp = now - 2 * hour
                            ),

                            // --- Front Desk Coordinator & Priya Patel ---
                            TeamActivityLogEntity(
                                actorMemberId = null,
                                actorName = "Account Owner",
                                roleId = deskRoleId,
                                roleNameSnapshot = "Front Desk Coordinator",
                                activityScope = TeamActivityScope.ROLE_ADMIN,
                                category = TeamActivityCategory.ROLE_MANAGEMENT,
                                permissionKey = RolePermissionEngine.RM_ROLES_CREATE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_ROLES_CREATE),
                                actionTitle = "Created Role",
                                actionDetails = "Created Advanced role \"Front Desk Coordinator\" for daily slot monitoring and arrivals.",
                                targetName = "Front Desk Coordinator",
                                timestamp = now - 3 * day
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = priyaId,
                                actorName = "Priya Patel",
                                roleId = deskRoleId,
                                roleNameSnapshot = "Front Desk Coordinator",
                                activityScope = TeamActivityScope.MEMBER_ACTION,
                                category = TeamActivityCategory.DATE_MANAGEMENT,
                                permissionKey = RolePermissionEngine.DM_MANAGE_SLOTS,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.DM_MANAGE_SLOTS),
                                actionTitle = "Toggled Time Slot Off",
                                actionDetails = "Turned off 18:00–19:00 maintenance slot on ${loft.name}.",
                                targetName = loft.name,
                                timestamp = now - 1 * day
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = priyaId,
                                actorName = "Priya Patel",
                                roleId = deskRoleId,
                                roleNameSnapshot = "Front Desk Coordinator",
                                activityScope = TeamActivityScope.MEMBER_ACTION,
                                category = TeamActivityCategory.CONFIRMED_BOOKINGS,
                                permissionKey = RolePermissionEngine.CB_VIEW,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.CB_VIEW),
                                actionTitle = "Checked Arrival Schedule",
                                actionDetails = "Reviewed upcoming arrival checklist and contact details for ${loft.name}.",
                                targetName = loft.name,
                                timestamp = now - 8 * hour
                            ),
                            TeamActivityLogEntity(
                                actorMemberId = null,
                                actorName = "Account Owner",
                                roleId = deskRoleId,
                                roleNameSnapshot = "Front Desk Coordinator",
                                activityScope = TeamActivityScope.ROLE_ADMIN,
                                category = TeamActivityCategory.ROLE_MANAGEMENT,
                                permissionKey = RolePermissionEngine.RM_PEOPLE_CHANGE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_CHANGE),
                                actionTitle = "Disabled Team Account",
                                actionDetails = "Temporarily disabled account access for Priya Patel.",
                                targetName = "Priya Patel",
                                timestamp = now - 2 * hour
                            )
                        )
                    )
                }
            }
        }
    }

    private suspend fun seedBidsAndBookingsIfEmpty(
        bidDao: BidDao,
        bookingDao: BookingDao,
        ballroom: EventSpaceEntity,
        loft: EventSpaceEntity,
        courtyard: EventSpaceEntity,
        ballroomFacilities: List<CatalogueItemEntity>
    ) {
        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        val today = BookingPolicyEngine.todayIso()

        val greenRoom = ballroomFacilities.firstOrNull { it.name.contains("Green Room", ignoreCase = true) }
        val prepKitchen = ballroomFacilities.firstOrNull { it.name.contains("Kitchen", ignoreCase = true) }
        val avTech = ballroomFacilities.firstOrNull { it.name.contains("Technician", ignoreCase = true) }

        val sampleBallroomAnswersJson = AddOnJsonCodec.serializeQuestionAnswers(
            listOf(
                CustomQuestionAnswerSnapshot(
                    questionId = "q_ballroom_catering",
                    questionText = "Will you bring an external licensed caterer or alcohol service?",
                    kind = CustomQuestionKind.FIXED,
                    fixedOptions = listOf("External Licensed Caterer", "Bar / Alcohol Service", "No Food or Drinks"),
                    allowMultipleSelections = true,
                    isRequired = true,
                    selectedOptions = listOf("External Licensed Caterer", "Bar / Alcohol Service")
                ),
                CustomQuestionAnswerSnapshot(
                    questionId = "q_ballroom_layout",
                    questionText = "Preferred seating layout & stage notes",
                    kind = CustomQuestionKind.OPEN,
                    openAnswerType = OpenAnswerType.LONG_TEXT,
                    isRequired = false,
                    openAnswerText = "18 banquet round tables facing the North acoustic stage with a central aisle."
                )
            )
        )

        if (bidDao.countProposals() == 0) {
            val ballroomMainPic = ballroom.allImageUris().firstOrNull() ?: ballroom.coverImageUri
            val loftMainPic = loft.allImageUris().firstOrNull() ?: loft.coverImageUri
            val courtyardMainPic = courtyard.allImageUris().firstOrNull() ?: courtyard.coverImageUri

            // 1. PENDING_REVIEW — Multi-period proposal with attached Additional Space + Space-Owned Facilities/Services & Custom Answers
            val galaDate1 = BookingPolicyEngine.addDaysIso(today, 18)
            val galaDate2 = BookingPolicyEngine.addDaysIso(today, 19)
            val galaPeriod1AddOns = buildList {
                add(
                    PeriodAddOnSelection(
                        addOnType = PeriodAddOnType.LINKED_SPACE,
                        targetId = courtyard.id,
                        nameSnapshot = courtyard.name,
                        startingPriceSubtotal = 220.0,
                        offerAmount = 220.0,
                        selectedTimeRangesLabel = "17:00–19:00",
                        selectedSlotStartTimes = listOf("17:00", "18:00"),
                        coverImageUri = courtyardMainPic
                    )
                )
                if (greenRoom != null) {
                    add(
                        PeriodAddOnSelection(
                            addOnType = PeriodAddOnType.FACILITY,
                            targetId = greenRoom.id,
                            nameSnapshot = greenRoom.name,
                            startingPriceSubtotal = 180.0,
                            offerAmount = 170.0,
                            selectedTimeRangesLabel = "17:00–22:00",
                            selectedSlotStartTimes = listOf("17:00", "18:00", "19:00", "20:00", "21:00"),
                            coverImageUri = greenRoom.allImageUris().firstOrNull()
                        )
                    )
                }
                if (avTech != null) {
                    add(
                        PeriodAddOnSelection(
                            addOnType = PeriodAddOnType.SERVICE,
                            targetId = avTech.id,
                            nameSnapshot = avTech.name,
                            startingPriceSubtotal = 285.0,
                            offerAmount = 270.0,
                            selectedTimeRangesLabel = "18:00–21:00",
                            selectedSlotStartTimes = listOf("18:00", "19:00", "20:00"),
                            coverImageUri = avTech.allImageUris().firstOrNull()
                        )
                    )
                }
            }
            val galaAddOnStarting = galaPeriod1AddOns.sumOf { it.startingPriceSubtotal }
            val galaAddOnOffer = galaPeriod1AddOns.sumOf { it.offerAmount }

            bidDao.insertProposalWithPeriods(
                proposal = BidProposalEntity(
                    spaceId = ballroom.id,
                    spaceNameSnapshot = ballroom.name,
                    spaceCoverImageUriSnapshot = ballroomMainPic,
                    spaceTypeSnapshot = ballroom.spaceType,
                    bidderName = "Alex Rivera",
                    bidderEmail = "alex.rivera@example.com",
                    bidderPhone = "+1 415 555 0148",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = false,
                    customerContactSharingEnabled = true,
                    currency = ballroom.currency,
                    activityName = "Autumn Charity Gala 2026",
                    activityType = "Gala / Fundraiser",
                    plannedUseDescription = "Formal evening fundraiser dinner with live acoustic quartet, silent auction tables, and keynote presentation.",
                    expectedAttendees = 180,
                    setupEquipmentNotes = "Needs stage podium, dual projectors, and catering prep kitchen access.",
                    customQuestionAnswersJson = sampleBallroomAnswersJson,
                    totalStartingPrice = 1500.0 + galaAddOnStarting,
                    totalOfferAmount = 1420.0 + galaAddOnOffer,
                    isPlatformPaymentsSnapshot = false,
                    paymentGateTimerMinutesSnapshot = ballroom.paymentGateTimerMinutes,
                    refundCutoffDaysSnapshot = ballroom.refundCutoffDays,
                    status = BidProposalStatus.PENDING_REVIEW,
                    currentVersion = 1,
                    awaitingParty = NegotiationActor.OWNER,
                    submittedAt = now - 5 * hour,
                    updatedAt = now - 2 * hour
                ),
                periods = listOf(
                    BidPeriodEntity(
                        spaceId = ballroom.id,
                        blockKey = "period_1",
                        dateIso = galaDate1,
                        startTime = "17:00",
                        endTime = "22:00",
                        slotStartTimesJson = JSONArray(listOf("17:00", "18:00", "19:00", "20:00", "21:00")).toString(),
                        slotCount = 5,
                        startingPricePerSlot = 150.0,
                        startingPriceSubtotal = 750.0,
                        offerAmount = 720.0,
                        minRequiredTotalSnapshot = 600.0,
                        attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(galaPeriod1AddOns)
                    ),
                    BidPeriodEntity(
                        spaceId = ballroom.id,
                        blockKey = "period_2",
                        dateIso = galaDate2,
                        startTime = "10:00",
                        endTime = "15:00",
                        slotStartTimesJson = JSONArray(listOf("10:00", "11:00", "12:00", "13:00", "14:00")).toString(),
                        slotCount = 5,
                        startingPricePerSlot = 150.0,
                        startingPriceSubtotal = 750.0,
                        offerAmount = 700.0,
                        minRequiredTotalSnapshot = 600.0
                    )
                ),
                initialEvents = listOf(
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 1,
                        blockKey = "period_1",
                        blockLabel = "$galaDate1 (17:00–22:00)",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Period Offer",
                        oldValue = "—",
                        proposedValue = "$galaDate1 • 17:00–22:00 • USD 720.00 + Add-Ons",
                        outcome = "SUBMITTED",
                        timestamp = now - 5 * hour
                    ),
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 1,
                        blockKey = "period_2",
                        blockLabel = "$galaDate2 (10:00–15:00)",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Period Offer",
                        oldValue = "—",
                        proposedValue = "$galaDate2 • 10:00–15:00 • USD 700.00",
                        outcome = "SUBMITTED",
                        timestamp = now - 5 * hour
                    )
                )
            )

            // 2. COUNTER_BY_CUSTOMER — Needs Owner Action with granular Schedule, Main Price, Add-On alteration, and Customer-removed notice
            val launchDate = BookingPolicyEngine.addDaysIso(today, 21)
            val launchCourtyardKey = NegotiationChangeKeys.addOnIdentityKey(PeriodAddOnType.LINKED_SPACE, courtyard.id)
            val launchAddOns = listOf(
                PeriodAddOnSelection(
                    addOnType = PeriodAddOnType.LINKED_SPACE,
                    targetId = courtyard.id,
                    nameSnapshot = courtyard.name,
                    categoryLabel = "Event Space",
                    startingPriceSubtotal = 220.0,
                    offerAmount = 210.0,
                    selectedTimeRangesLabel = "10:00–12:00",
                    selectedSlotStartTimes = listOf("10:00", "11:00"),
                    coverImageUri = courtyardMainPic
                )
            )
            val launchPendingAddOns = listOf(
                PendingAddOnAlteration(
                    addOnKey = launchCourtyardKey,
                    addOnType = PeriodAddOnType.LINKED_SPACE,
                    targetId = courtyard.id,
                    nameSnapshot = courtyard.name,
                    changeType = PeriodAddOnChangeType.ALTER,
                    proposedOfferAmount = 195.0,
                    proposedSlotStartTimes = listOf("11:00", "12:00"),
                    proposedTimeRangesLabel = "11:00–13:00"
                )
            )
            val launchRemovedNotices = listOf(
                RemovedAddOnNotice(
                    addOnKey = "SERVICE_999",
                    nameSnapshot = "Dedicated AV Technician",
                    removedByActor = NegotiationActor.CUSTOMER,
                    removedAtVersion = 3
                )
            )
            bidDao.insertProposalWithPeriods(
                proposal = BidProposalEntity(
                    spaceId = loft.id,
                    spaceNameSnapshot = loft.name,
                    spaceCoverImageUriSnapshot = loftMainPic,
                    spaceTypeSnapshot = loft.spaceType,
                    bidderName = "Marcus Thorne",
                    bidderEmail = "marcus.thorne@pulsewearables.io",
                    bidderPhone = "+1 415 555 0144",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = true,
                    customerContactSharingEnabled = true,
                    currency = loft.currency,
                    activityName = "Q4 Product Launch Showcase",
                    activityType = "Workshop / Showcase",
                    plannedUseDescription = "Press demo day for wearable hardware launch with 4 interactive demo stations and refreshments.",
                    expectedAttendees = 38,
                    setupEquipmentNotes = "Requires fiber Wi-Fi and 4 modular work tables.",
                    totalStartingPrice = 610.0,
                    totalOfferAmount = 570.0,
                    isPlatformPaymentsSnapshot = loft.isPlatformPaymentsEnabled,
                    paymentGateTimerMinutesSnapshot = loft.paymentGateTimerMinutes,
                    refundCutoffDaysSnapshot = loft.refundCutoffDays,
                    status = BidProposalStatus.COUNTER_BY_CUSTOMER,
                    currentVersion = 3,
                    awaitingParty = NegotiationActor.OWNER,
                    submittedAt = now - 26 * hour,
                    updatedAt = now - 3 * hour
                ),
                periods = listOf(
                    BidPeriodEntity(
                        spaceId = loft.id,
                        blockKey = "period_1",
                        dateIso = launchDate,
                        startTime = "10:00",
                        endTime = "16:00",
                        slotStartTimesJson = JSONArray(listOf("10:00", "11:00", "12:00", "13:00", "14:00", "15:00")).toString(),
                        slotCount = 6,
                        startingPricePerSlot = 65.0,
                        startingPriceSubtotal = 390.0,
                        offerAmount = 360.0,
                        minRequiredTotalSnapshot = 300.0,
                        attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(launchAddOns),
                        pendingChangeType = PeriodPendingChangeType.ALTER,
                        pendingDateIso = launchDate,
                        pendingStartTime = "11:00",
                        pendingEndTime = "17:00",
                        pendingSlotStartTimesJson = JSONArray(listOf("11:00", "12:00", "13:00", "14:00", "15:00", "16:00")).toString(),
                        pendingSlotCount = 6,
                        pendingOfferAmount = 385.0,
                        pendingProposedBy = NegotiationActor.CUSTOMER,
                        pendingAddOnChangesJson = NegotiationChangeJsonCodec.serializePendingAddOnChanges(launchPendingAddOns),
                        removedAddOnNoticesJson = NegotiationChangeJsonCodec.serializeRemovedAddOnNotices(launchRemovedNotices)
                    )
                ),
                initialEvents = listOf(
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 1,
                        blockKey = "period_1",
                        blockLabel = "$launchDate (10:00–16:00)",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Period Offer",
                        oldValue = "—",
                        proposedValue = "$launchDate • 10:00–16:00 • USD 340.00",
                        outcome = "SUBMITTED",
                        timestamp = now - 26 * hour
                    ),
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 2,
                        blockKey = "period_1",
                        blockLabel = "$launchDate (10:00–16:00)",
                        actor = NegotiationActor.OWNER,
                        fieldName = "Period Offer",
                        oldValue = "USD 340.00",
                        proposedValue = "USD 390.00",
                        outcome = "PROPOSED",
                        timestamp = now - 14 * hour
                    ),
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 3,
                        blockKey = "period_1",
                        blockLabel = "$launchDate (11:00–17:00)",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Time & Offer",
                        oldValue = "10:00–16:00 • USD 360.00",
                        proposedValue = "11:00–17:00 • USD 385.00",
                        outcome = "PROPOSED",
                        timestamp = now - 3 * hour
                    )
                )
            )

            // 3. TERMS_AGREED — Ready for Owner Final Review & Payment Gate
            val dinnerDate = BookingPolicyEngine.addDaysIso(today, 25)
            bidDao.insertProposalWithPeriods(
                proposal = BidProposalEntity(
                    spaceId = ballroom.id,
                    spaceNameSnapshot = ballroom.name,
                    spaceCoverImageUriSnapshot = ballroomMainPic,
                    spaceTypeSnapshot = ballroom.spaceType,
                    bidderName = "Sophia Chen",
                    bidderEmail = "sophia.chen@founderscircle.co",
                    bidderPhone = "+1 415 555 0175",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = false,
                    customerContactSharingEnabled = false,
                    currency = ballroom.currency,
                    activityName = "Tech Founders Fireside Dinner",
                    activityType = "Banquet / Networking",
                    plannedUseDescription = "Private sit-down dinner and fireside Q&A for 110 startup founders and investors.",
                    expectedAttendees = 110,
                    setupEquipmentNotes = "Two handheld wireless mics and warm ambient lighting.",
                    totalStartingPrice = 900.0,
                    totalOfferAmount = 875.0,
                    isPlatformPaymentsSnapshot = ballroom.isPlatformPaymentsEnabled,
                    paymentGateTimerMinutesSnapshot = ballroom.paymentGateTimerMinutes,
                    refundCutoffDaysSnapshot = ballroom.refundCutoffDays,
                    status = BidProposalStatus.TERMS_AGREED,
                    currentVersion = 2,
                    awaitingParty = NegotiationActor.OWNER,
                    submittedAt = now - 30 * hour,
                    updatedAt = now - 4 * hour
                ),
                periods = listOf(
                    BidPeriodEntity(
                        spaceId = ballroom.id,
                        blockKey = "period_1",
                        dateIso = dinnerDate,
                        startTime = "16:00",
                        endTime = "22:00",
                        slotStartTimesJson = JSONArray(listOf("16:00", "17:00", "18:00", "19:00", "20:00", "21:00")).toString(),
                        slotCount = 6,
                        startingPricePerSlot = 150.0,
                        startingPriceSubtotal = 900.0,
                        offerAmount = 875.0,
                        minRequiredTotalSnapshot = 720.0
                    )
                ),
                initialEvents = listOf(
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 1,
                        blockKey = "period_1",
                        blockLabel = "$dinnerDate (16:00–22:00)",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Period Offer",
                        oldValue = "—",
                        proposedValue = "$dinnerDate • 16:00–22:00 • USD 875.00",
                        outcome = "SUBMITTED",
                        timestamp = now - 30 * hour
                    ),
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 2,
                        blockKey = "PROPOSAL",
                        blockLabel = "Whole Proposal",
                        actor = NegotiationActor.OWNER,
                        fieldName = "Agreement Status",
                        oldValue = "Pending Review",
                        proposedValue = "Terms Agreed (Ready for Final Review)",
                        outcome = "TERMS_AGREED",
                        timestamp = now - 4 * hour
                    )
                )
            )

            // 4. COUNTER_BY_OWNER — Waiting on Customer response with granular Main Price & Attached Space alterations
            val popupDate = BookingPolicyEngine.addDaysIso(today, 29)
            val popupCourtyardKey = NegotiationChangeKeys.addOnIdentityKey(PeriodAddOnType.LINKED_SPACE, courtyard.id)
            val popupAddOns = listOf(
                PeriodAddOnSelection(
                    addOnType = PeriodAddOnType.LINKED_SPACE,
                    targetId = courtyard.id,
                    nameSnapshot = courtyard.name,
                    categoryLabel = "Event Space",
                    startingPriceSubtotal = 220.0,
                    offerAmount = 200.0,
                    selectedTimeRangesLabel = "12:00–14:00",
                    selectedSlotStartTimes = listOf("12:00", "13:00"),
                    coverImageUri = courtyardMainPic
                )
            )
            val popupPendingAddOns = listOf(
                PendingAddOnAlteration(
                    addOnKey = popupCourtyardKey,
                    addOnType = PeriodAddOnType.LINKED_SPACE,
                    targetId = courtyard.id,
                    nameSnapshot = courtyard.name,
                    changeType = PeriodAddOnChangeType.ALTER,
                    proposedOfferAmount = 220.0,
                    proposedSlotStartTimes = listOf("13:00", "14:00"),
                    proposedTimeRangesLabel = "13:00–15:00"
                )
            )
            bidDao.insertProposalWithPeriods(
                proposal = BidProposalEntity(
                    spaceId = loft.id,
                    spaceNameSnapshot = loft.name,
                    spaceCoverImageUriSnapshot = loftMainPic,
                    spaceTypeSnapshot = loft.spaceType,
                    bidderName = "Liam O'Connor",
                    bidderEmail = "liam@indieprintstudio.art",
                    bidderPhone = "+1 415 555 0163",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = true,
                    customerContactSharingEnabled = false,
                    currency = loft.currency,
                    activityName = "Indie Art Pop-Up Exhibition",
                    activityType = "Art Exhibit",
                    plannedUseDescription = "Curated weekend print and ceramic showcase featuring 8 local artists.",
                    expectedAttendees = 40,
                    setupEquipmentNotes = "Track lighting dimmed to 75% and open floor layout.",
                    totalStartingPrice = 545.0,
                    totalOfferAmount = 490.0,
                    isPlatformPaymentsSnapshot = loft.isPlatformPaymentsEnabled,
                    paymentGateTimerMinutesSnapshot = loft.paymentGateTimerMinutes,
                    refundCutoffDaysSnapshot = loft.refundCutoffDays,
                    status = BidProposalStatus.COUNTER_BY_OWNER,
                    currentVersion = 2,
                    awaitingParty = NegotiationActor.CUSTOMER,
                    submittedAt = now - 20 * hour,
                    updatedAt = now - 6 * hour
                ),
                periods = listOf(
                    BidPeriodEntity(
                        spaceId = loft.id,
                        blockKey = "period_1",
                        dateIso = popupDate,
                        startTime = "12:00",
                        endTime = "17:00",
                        slotStartTimesJson = JSONArray(listOf("12:00", "13:00", "14:00", "15:00", "16:00")).toString(),
                        slotCount = 5,
                        startingPricePerSlot = 65.0,
                        startingPriceSubtotal = 325.0,
                        offerAmount = 290.0,
                        minRequiredTotalSnapshot = 250.0,
                        attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(popupAddOns),
                        pendingChangeType = PeriodPendingChangeType.ALTER,
                        pendingDateIso = popupDate,
                        pendingStartTime = "12:00",
                        pendingEndTime = "17:00",
                        pendingSlotStartTimesJson = JSONArray(listOf("12:00", "13:00", "14:00", "15:00", "16:00")).toString(),
                        pendingSlotCount = 5,
                        pendingOfferAmount = 315.0,
                        pendingProposedBy = NegotiationActor.OWNER,
                        pendingAddOnChangesJson = NegotiationChangeJsonCodec.serializePendingAddOnChanges(popupPendingAddOns)
                    )
                ),
                initialEvents = listOf(
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 1,
                        blockKey = "period_1",
                        blockLabel = "$popupDate (12:00–17:00)",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Period Offer",
                        oldValue = "—",
                        proposedValue = "$popupDate • 12:00–17:00 • USD 290.00",
                        outcome = "SUBMITTED",
                        timestamp = now - 20 * hour
                    ),
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 2,
                        blockKey = "period_1",
                        blockLabel = "$popupDate (12:00–17:00)",
                        actor = NegotiationActor.OWNER,
                        fieldName = "Period Offer",
                        oldValue = "USD 290.00",
                        proposedValue = "USD 315.00",
                        outcome = "PROPOSED",
                        timestamp = now - 6 * hour
                    )
                )
            )
        }

        if (bookingDao.countBookings() == 0) {
            val ballroomMainPic = ballroom.allImageUris().firstOrNull() ?: ballroom.coverImageUri
            val loftMainPic = loft.allImageUris().firstOrNull() ?: loft.coverImageUri

            // Confirmed Order 1: RESERVED (Two-Way Reservation Agreement on Grand Oak Ballroom with Attached Add-Ons & Answers)
            val weddingDate = BookingPolicyEngine.addDaysIso(today, 10)
            val weddingAddOns = buildList {
                if (greenRoom != null) {
                    add(
                        PeriodAddOnSelection(
                            addOnType = PeriodAddOnType.FACILITY,
                            targetId = greenRoom.id,
                            nameSnapshot = greenRoom.name,
                            startingPriceSubtotal = 180.0,
                            offerAmount = 180.0,
                            selectedTimeRangesLabel = "14:00–22:00",
                            selectedSlotStartTimes = listOf("14:00", "15:00", "16:00", "17:00", "18:00", "19:00", "20:00", "21:00"),
                            coverImageUri = greenRoom.allImageUris().firstOrNull()
                        )
                    )
                }
                if (prepKitchen != null) {
                    add(
                        PeriodAddOnSelection(
                            addOnType = PeriodAddOnType.FACILITY,
                            targetId = prepKitchen.id,
                            nameSnapshot = prepKitchen.name,
                            startingPriceSubtotal = 375.0,
                            offerAmount = 360.0,
                            selectedTimeRangesLabel = "15:00–20:00",
                            selectedSlotStartTimes = listOf("15:00", "16:00", "17:00", "18:00", "19:00"),
                            coverImageUri = prepKitchen.allImageUris().firstOrNull()
                        )
                    )
                }
            }
            val weddingAddOnStarting = weddingAddOns.sumOf { it.startingPriceSubtotal }
            val weddingAddOnOffer = weddingAddOns.sumOf { it.offerAmount }

            val weddingProposalId = bidDao.insertProposalWithPeriods(
                proposal = BidProposalEntity(
                    spaceId = ballroom.id,
                    spaceNameSnapshot = ballroom.name,
                    spaceCoverImageUriSnapshot = ballroomMainPic,
                    spaceTypeSnapshot = ballroom.spaceType,
                    bidderName = "Chloe Sterling",
                    bidderEmail = "chloe.sterling@example.com",
                    bidderPhone = "+1 415 555 0118",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = true,
                    customerContactSharingEnabled = true,
                    currency = ballroom.currency,
                    activityName = "Sterling-Nguyen Wedding Reception",
                    activityType = "Wedding",
                    plannedUseDescription = "Evening wedding banquet, cocktail hour, and dance reception with bridal suite access.",
                    expectedAttendees = 210,
                    setupEquipmentNotes = "Round tables for 210 guests, dance floor clear, valet parking.",
                    customQuestionAnswersJson = sampleBallroomAnswersJson,
                    totalStartingPrice = 1200.0 + weddingAddOnStarting,
                    totalOfferAmount = 1200.0 + weddingAddOnOffer,
                    isPlatformPaymentsSnapshot = false,
                    paymentGateTimerMinutesSnapshot = ballroom.paymentGateTimerMinutes,
                    refundCutoffDaysSnapshot = ballroom.refundCutoffDays,
                    status = BidProposalStatus.RESERVED,
                    currentVersion = 2,
                    awaitingParty = NegotiationActor.SYSTEM,
                    submittedAt = now - 120 * hour,
                    confirmedAtMillis = now - 96 * hour,
                    updatedAt = now - 24 * hour
                ),
                periods = listOf(
                    BidPeriodEntity(
                        spaceId = ballroom.id,
                        blockKey = "period_1",
                        dateIso = weddingDate,
                        startTime = "14:00",
                        endTime = "22:00",
                        slotStartTimesJson = JSONArray(listOf("14:00", "15:00", "16:00", "17:00", "18:00", "19:00", "20:00", "21:00")).toString(),
                        slotCount = 8,
                        startingPricePerSlot = 150.0,
                        startingPriceSubtotal = 1200.0,
                        offerAmount = 1200.0,
                        minRequiredTotalSnapshot = 960.0,
                        attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(weddingAddOns)
                    )
                ),
                initialEvents = listOf(
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 1,
                        blockKey = "period_1",
                        blockLabel = "$weddingDate (14:00–22:00)",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Period Offer",
                        oldValue = "—",
                        proposedValue = "$weddingDate • 14:00–22:00 • USD 1200.00 + Add-Ons",
                        outcome = "SUBMITTED",
                        timestamp = now - 120 * hour
                    ),
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 2,
                        blockKey = "PROPOSAL",
                        blockLabel = "Whole Proposal",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Reservation Agreement",
                        oldValue = "Awaiting Agreement",
                        proposedValue = "Reserved (USD ${String.format(java.util.Locale.US, "%.2f", 1200.0 + weddingAddOnOffer)})",
                        outcome = "CONFIRMED",
                        timestamp = now - 96 * hour
                    )
                )
            )
            bookingDao.createBookingWithInitialEvent(
                booking = ConfirmedBookingEntity(
                    proposalId = weddingProposalId,
                    spaceId = ballroom.id,
                    spaceNameSnapshot = ballroom.name,
                    spaceCoverImageUriSnapshot = ballroomMainPic,
                    spaceTypeSnapshot = ballroom.spaceType,
                    spaceAddressSnapshot = ballroom.address,
                    bidderName = "Chloe Sterling",
                    bidderEmail = "chloe.sterling@example.com",
                    bidderPhone = "+1 415 555 0118",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = true,
                    customerContactSharingEnabled = true,
                    currency = ballroom.currency,
                    isPlatformPaymentsSnapshot = false,
                    refundCutoffDaysSnapshot = ballroom.refundCutoffDays,
                    agreedVersionSnapshot = 2,
                    activityName = "Sterling-Nguyen Wedding Reception",
                    activityType = "Wedding",
                    plannedUseDescription = "Evening wedding banquet, cocktail hour, and dance reception with bridal suite access.",
                    expectedAttendees = 210,
                    setupNotes = "Round tables for 210 guests, dance floor clear, valet parking.",
                    customQuestionAnswersJson = sampleBallroomAnswersJson,
                    agreedPeriodsJson = BookingPolicyEngine.serializePeriodsSnapshot(
                        listOf(
                            BookingPeriodSnapshot(
                                blockKey = "period_1",
                                dateIso = weddingDate,
                                startTime = "14:00",
                                endTime = "22:00",
                                slotCount = 8,
                                agreedOfferAmount = 1200.0,
                                attachedAddOns = weddingAddOns
                            )
                        )
                    ),
                    firstDateIso = weddingDate,
                    lastDateIso = weddingDate,
                    totalBookedMinutes = 480,
                    totalAgreedAmount = 1200.0 + weddingAddOnOffer,
                    status = ConfirmedBookingStatus.RESERVED,
                    payoutStage = PayoutStageStatus.NOT_APPLICABLE,
                    confirmedAt = now - 96 * hour,
                    updatedAt = now - 24 * hour
                ),
                initialEvent = BookingLifecycleEventEntity(
                    bookingId = 0L,
                    eventType = BookingLifecycleEventType.BOOKING_CONFIRMED,
                    actor = NegotiationActor.SYSTEM,
                    summary = "Reservation confirmed via two-way agreement (Version #2).",
                    timestamp = now - 96 * hour
                )
            )

            // Confirmed Order 2: RESERVED (Direct Two-Way Agreement on Downtown Creative Loft)
            val shootDate = BookingPolicyEngine.addDaysIso(today, 15)
            val shootProposalId = bidDao.insertProposalWithPeriods(
                proposal = BidProposalEntity(
                    spaceId = loft.id,
                    spaceNameSnapshot = loft.name,
                    spaceCoverImageUriSnapshot = loftMainPic,
                    spaceTypeSnapshot = loft.spaceType,
                    bidderName = "Naomi Brooks",
                    bidderEmail = "naomi@solsticemag.com",
                    bidderPhone = "+1 415 555 0131",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = false,
                    customerContactSharingEnabled = true,
                    currency = loft.currency,
                    activityName = "Solstice Fashion Editorial Shoot",
                    activityType = "Photo Shoot",
                    plannedUseDescription = "Full-day daylight lookbook photography session with wardrobe rack and makeup station.",
                    expectedAttendees = 14,
                    setupEquipmentNotes = "Freight elevator access at 09:00 for lighting stands.",
                    totalStartingPrice = 390.0,
                    totalOfferAmount = 390.0,
                    isPlatformPaymentsSnapshot = false,
                    paymentGateTimerMinutesSnapshot = loft.paymentGateTimerMinutes,
                    refundCutoffDaysSnapshot = loft.refundCutoffDays,
                    status = BidProposalStatus.RESERVED,
                    currentVersion = 1,
                    awaitingParty = NegotiationActor.SYSTEM,
                    submittedAt = now - 72 * hour,
                    confirmedAtMillis = now - 50 * hour,
                    updatedAt = now - 50 * hour
                ),
                periods = listOf(
                    BidPeriodEntity(
                        spaceId = loft.id,
                        blockKey = "period_1",
                        dateIso = shootDate,
                        startTime = "09:00",
                        endTime = "15:00",
                        slotStartTimesJson = JSONArray(listOf("09:00", "10:00", "11:00", "12:00", "13:00", "14:00")).toString(),
                        slotCount = 6,
                        startingPricePerSlot = 65.0,
                        startingPriceSubtotal = 390.0,
                        offerAmount = 390.0,
                        minRequiredTotalSnapshot = 300.0
                    )
                ),
                initialEvents = listOf(
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 1,
                        blockKey = "PROPOSAL",
                        blockLabel = "Whole Proposal",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Direct Agreement",
                        oldValue = "Awaiting Agreement",
                        proposedValue = "Reserved (Direct Agreement)",
                        outcome = "CONFIRMED",
                        timestamp = now - 50 * hour
                    )
                )
            )
            bookingDao.createBookingWithInitialEvent(
                booking = ConfirmedBookingEntity(
                    proposalId = shootProposalId,
                    spaceId = loft.id,
                    spaceNameSnapshot = loft.name,
                    spaceCoverImageUriSnapshot = loftMainPic,
                    spaceTypeSnapshot = loft.spaceType,
                    spaceAddressSnapshot = loft.address,
                    bidderName = "Naomi Brooks",
                    bidderEmail = "naomi@solsticemag.com",
                    bidderPhone = "+1 415 555 0131",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = false,
                    customerContactSharingEnabled = true,
                    currency = loft.currency,
                    isPlatformPaymentsSnapshot = false,
                    refundCutoffDaysSnapshot = loft.refundCutoffDays,
                    agreedVersionSnapshot = 1,
                    activityName = "Solstice Fashion Editorial Shoot",
                    activityType = "Photo Shoot",
                    plannedUseDescription = "Full-day daylight lookbook photography session with wardrobe rack and makeup station.",
                    expectedAttendees = 14,
                    setupNotes = "Freight elevator access at 09:00 for lighting stands.",
                    agreedPeriodsJson = BookingPolicyEngine.serializePeriodsSnapshot(
                        listOf(
                            BookingPeriodSnapshot(
                                blockKey = "period_1",
                                dateIso = shootDate,
                                startTime = "09:00",
                                endTime = "15:00",
                                slotCount = 6,
                                agreedOfferAmount = 390.0
                            )
                        )
                    ),
                    firstDateIso = shootDate,
                    lastDateIso = shootDate,
                    totalBookedMinutes = 360,
                    totalAgreedAmount = 390.0,
                    status = ConfirmedBookingStatus.RESERVED,
                    payoutStage = PayoutStageStatus.NOT_APPLICABLE,
                    confirmedAt = now - 50 * hour,
                    updatedAt = now - 50 * hour
                ),
                initialEvent = BookingLifecycleEventEntity(
                    bookingId = 0L,
                    eventType = BookingLifecycleEventType.BOOKING_CONFIRMED,
                    actor = NegotiationActor.SYSTEM,
                    summary = "Booking confirmed as Reserved (Version #1). Direct two-way agreement completed; offline settlement applies.",
                    timestamp = now - 50 * hour
                )
            )

            // Confirmed Order 3: COMPLETED (Reservation completed)
            val summitDate = BookingPolicyEngine.addDaysIso(today, -7)
            val summitProposalId = bidDao.insertProposalWithPeriods(
                proposal = BidProposalEntity(
                    spaceId = ballroom.id,
                    spaceNameSnapshot = ballroom.name,
                    spaceCoverImageUriSnapshot = ballroomMainPic,
                    spaceTypeSnapshot = ballroom.spaceType,
                    bidderName = "Daniel Park",
                    bidderEmail = "daniel.park@meridiangroup.com",
                    bidderPhone = "+1 415 555 0186",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = true,
                    customerContactSharingEnabled = true,
                    currency = ballroom.currency,
                    activityName = "Meridian Annual Leadership Summit",
                    activityType = "Conference",
                    plannedUseDescription = "Full-day executive leadership conference with keynote stage and breakout seating.",
                    expectedAttendees = 220,
                    setupEquipmentNotes = "Dual 4K projectors, 4 lapel microphones, and theater seating.",
                    totalStartingPrice = 1500.0,
                    totalOfferAmount = 1500.0,
                    isPlatformPaymentsSnapshot = false,
                    paymentGateTimerMinutesSnapshot = ballroom.paymentGateTimerMinutes,
                    refundCutoffDaysSnapshot = ballroom.refundCutoffDays,
                    status = BidProposalStatus.RESERVED,
                    currentVersion = 1,
                    awaitingParty = NegotiationActor.SYSTEM,
                    submittedAt = now - 360 * hour,
                    confirmedAtMillis = now - 320 * hour,
                    updatedAt = now - 72 * hour
                ),
                periods = listOf(
                    BidPeriodEntity(
                        spaceId = ballroom.id,
                        blockKey = "period_1",
                        dateIso = summitDate,
                        startTime = "08:00",
                        endTime = "18:00",
                        slotStartTimesJson = JSONArray(
                            listOf("08:00", "09:00", "10:00", "11:00", "12:00", "13:00", "14:00", "15:00", "16:00", "17:00")
                        ).toString(),
                        slotCount = 10,
                        startingPricePerSlot = 150.0,
                        startingPriceSubtotal = 1500.0,
                        offerAmount = 1500.0,
                        minRequiredTotalSnapshot = 1200.0
                    )
                ),
                initialEvents = listOf(
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 1,
                        blockKey = "PROPOSAL",
                        blockLabel = "Whole Proposal",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Reservation Agreement",
                        oldValue = "Awaiting Agreement",
                        proposedValue = "Reserved (USD 1500.00)",
                        outcome = "CONFIRMED",
                        timestamp = now - 320 * hour
                    )
                )
            )
            val summitBookingId = bookingDao.createBookingWithInitialEvent(
                booking = ConfirmedBookingEntity(
                    proposalId = summitProposalId,
                    spaceId = ballroom.id,
                    spaceNameSnapshot = ballroom.name,
                    spaceCoverImageUriSnapshot = ballroomMainPic,
                    spaceTypeSnapshot = ballroom.spaceType,
                    spaceAddressSnapshot = ballroom.address,
                    bidderName = "Daniel Park",
                    bidderEmail = "daniel.park@meridiangroup.com",
                    bidderPhone = "+1 415 555 0186",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = true,
                    customerContactSharingEnabled = true,
                    currency = ballroom.currency,
                    isPlatformPaymentsSnapshot = false,
                    refundCutoffDaysSnapshot = ballroom.refundCutoffDays,
                    agreedVersionSnapshot = 1,
                    activityName = "Meridian Annual Leadership Summit",
                    activityType = "Conference",
                    plannedUseDescription = "Full-day executive leadership conference with keynote stage and breakout seating.",
                    expectedAttendees = 220,
                    setupNotes = "Dual 4K projectors, 4 lapel microphones, and theater seating.",
                    agreedPeriodsJson = BookingPolicyEngine.serializePeriodsSnapshot(
                        listOf(
                            BookingPeriodSnapshot(
                                blockKey = "period_1",
                                dateIso = summitDate,
                                startTime = "08:00",
                                endTime = "18:00",
                                slotCount = 10,
                                agreedOfferAmount = 1500.0
                            )
                        )
                    ),
                    firstDateIso = summitDate,
                    lastDateIso = summitDate,
                    totalBookedMinutes = 600,
                    totalAgreedAmount = 1500.0,
                    status = ConfirmedBookingStatus.COMPLETED,
                    payoutStage = PayoutStageStatus.NOT_APPLICABLE,
                    confirmedAt = now - 320 * hour,
                    updatedAt = now - 72 * hour
                ),
                initialEvent = BookingLifecycleEventEntity(
                    bookingId = 0L,
                    eventType = BookingLifecycleEventType.BOOKING_CONFIRMED,
                    actor = NegotiationActor.SYSTEM,
                    summary = "Reservation confirmed via two-way agreement (Version #1).",
                    timestamp = now - 320 * hour
                )
            )
            if (summitBookingId > 0L) {
                bookingDao.insertLifecycleEvent(
                    BookingLifecycleEventEntity(
                        bookingId = summitBookingId,
                        eventType = BookingLifecycleEventType.BOOKING_COMPLETED,
                        actor = NegotiationActor.OWNER,
                        summary = "Event concluded and reservation marked Completed.",
                        timestamp = now - 72 * hour
                    )
                )
            }

            // Confirmed Order 4: Short 11:00–12:00 Reservation on Downtown Creative Loft (today + 2)
            // Demonstrates live slot-level "Unavailable" vs "Available" states on the linked Additional Event Space screen.
            val loftConflictDate = BookingPolicyEngine.addDaysIso(today, 2)
            val loftConflictProposalId = bidDao.insertProposalWithPeriods(
                proposal = BidProposalEntity(
                    spaceId = loft.id,
                    spaceNameSnapshot = loft.name,
                    spaceCoverImageUriSnapshot = loftMainPic,
                    spaceTypeSnapshot = loft.spaceType,
                    bidderName = "Jordan Kim",
                    bidderEmail = "jordan@kimpodcasts.fm",
                    bidderPhone = "+1 415 555 0199",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = false,
                    customerContactSharingEnabled = false,
                    currency = loft.currency,
                    activityName = "Midday Studio Podcast Recording",
                    activityType = "Photo Shoot",
                    plannedUseDescription = "One-hour acoustic interview recording session.",
                    expectedAttendees = 6,
                    setupEquipmentNotes = "Two microphone stands.",
                    totalStartingPrice = 65.0,
                    totalOfferAmount = 65.0,
                    isPlatformPaymentsSnapshot = false,
                    paymentGateTimerMinutesSnapshot = loft.paymentGateTimerMinutes,
                    refundCutoffDaysSnapshot = loft.refundCutoffDays,
                    status = BidProposalStatus.RESERVED,
                    currentVersion = 1,
                    awaitingParty = NegotiationActor.SYSTEM,
                    submittedAt = now - 18 * hour,
                    confirmedAtMillis = now - 16 * hour,
                    updatedAt = now - 16 * hour
                ),
                periods = listOf(
                    BidPeriodEntity(
                        spaceId = loft.id,
                        blockKey = "period_1",
                        dateIso = loftConflictDate,
                        startTime = "11:00",
                        endTime = "12:00",
                        slotStartTimesJson = JSONArray(listOf("11:00")).toString(),
                        slotCount = 1,
                        startingPricePerSlot = 65.0,
                        startingPriceSubtotal = 65.0,
                        offerAmount = 65.0,
                        minRequiredTotalSnapshot = 50.0
                    )
                ),
                initialEvents = listOf(
                    NegotiationHistoryEventEntity(
                        proposalId = 0,
                        versionNumber = 1,
                        blockKey = "PROPOSAL",
                        blockLabel = "Whole Proposal",
                        actor = NegotiationActor.CUSTOMER,
                        fieldName = "Reservation Agreement",
                        oldValue = "Awaiting Agreement",
                        proposedValue = "Reserved (USD 65.00)",
                        outcome = "CONFIRMED",
                        timestamp = now - 16 * hour
                    )
                )
            )
            bookingDao.createBookingWithInitialEvent(
                booking = ConfirmedBookingEntity(
                    proposalId = loftConflictProposalId,
                    spaceId = loft.id,
                    spaceNameSnapshot = loft.name,
                    spaceCoverImageUriSnapshot = loftMainPic,
                    spaceTypeSnapshot = loft.spaceType,
                    spaceAddressSnapshot = loft.address,
                    bidderName = "Jordan Kim",
                    bidderEmail = "jordan@kimpodcasts.fm",
                    bidderPhone = "+1 415 555 0199",
                    ownerContactName = "Maya Lin",
                    ownerContactEmail = "maya.lin@venuebay.com",
                    ownerContactPhone = "+1 415 890 2311",
                    ownerContactSharingEnabled = false,
                    customerContactSharingEnabled = false,
                    currency = loft.currency,
                    isPlatformPaymentsSnapshot = false,
                    refundCutoffDaysSnapshot = loft.refundCutoffDays,
                    agreedVersionSnapshot = 1,
                    activityName = "Midday Studio Podcast Recording",
                    activityType = "Photo Shoot",
                    plannedUseDescription = "One-hour acoustic interview recording session.",
                    expectedAttendees = 6,
                    setupNotes = "Two microphone stands.",
                    agreedPeriodsJson = BookingPolicyEngine.serializePeriodsSnapshot(
                        listOf(
                            BookingPeriodSnapshot(
                                blockKey = "period_1",
                                dateIso = loftConflictDate,
                                startTime = "11:00",
                                endTime = "12:00",
                                slotCount = 1,
                                agreedOfferAmount = 65.0
                            )
                        )
                    ),
                    firstDateIso = loftConflictDate,
                    lastDateIso = loftConflictDate,
                    totalBookedMinutes = 60,
                    totalAgreedAmount = 65.0,
                    status = ConfirmedBookingStatus.RESERVED,
                    payoutStage = PayoutStageStatus.NOT_APPLICABLE,
                    confirmedAt = now - 16 * hour,
                    updatedAt = now - 16 * hour
                ),
                initialEvent = BookingLifecycleEventEntity(
                    bookingId = 0L,
                    eventType = BookingLifecycleEventType.BOOKING_CONFIRMED,
                    actor = NegotiationActor.SYSTEM,
                    summary = "Reservation confirmed via two-way agreement (Version #1).",
                    timestamp = now - 16 * hour
                )
            )
        }
    }
}
