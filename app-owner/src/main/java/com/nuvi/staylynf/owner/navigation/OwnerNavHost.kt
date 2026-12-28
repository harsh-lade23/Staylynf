package com.nuvi.staylynf.owner.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nuvi.staylynf.core.auth.StayLynfAuthManager
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.designsystem.component.BottomNavDestination
import com.nuvi.staylynf.core.designsystem.component.StayLynfBottomBar
import com.nuvi.staylynf.core.network.StayLynfApiService
import com.nuvi.staylynf.core.pdf.StayLynfPdfGenerator
import com.nuvi.staylynf.core.sync.SyncCoordinator
import com.nuvi.staylynf.owner.data.OwnerSyncRepository
import com.nuvi.staylynf.owner.ui.auth.AuthDestination
import com.nuvi.staylynf.owner.ui.auth.ManagerAuthViewModel
import com.nuvi.staylynf.owner.ui.auth.ManagerLoginRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.nuvi.staylynf.owner.ui.dashboard.OwnerDashboardRoute
import com.nuvi.staylynf.owner.ui.dashboard.OwnerDashboardViewModel
import com.nuvi.staylynf.owner.ui.ledger.ElectricityBillingScreen
import com.nuvi.staylynf.owner.ui.ledger.ExitSettlementScreen
import com.nuvi.staylynf.owner.ui.ledger.InvoiceDetailScreen
import com.nuvi.staylynf.owner.ui.ledger.RentLedgerRoute
import com.nuvi.staylynf.owner.ui.ledger.RentLedgerViewModel
import com.nuvi.staylynf.owner.ui.onboarding.PropertySetupRoute
import com.nuvi.staylynf.owner.ui.onboarding.PropertySetupViewModel
import com.nuvi.staylynf.owner.ui.operations.IssuesAndNoticesScreen
import com.nuvi.staylynf.owner.ui.operations.StaffSettingsScreen
import com.nuvi.staylynf.owner.ui.rooms.AddTenantScreen
import com.nuvi.staylynf.owner.ui.rooms.RoomDetailScreen
import com.nuvi.staylynf.owner.ui.rooms.RoomsRoute
import com.nuvi.staylynf.owner.ui.rooms.RoomsViewModel
import kotlinx.collections.immutable.persistentListOf

object OwnerRoutes {
    const val LOGIN = "login"
    const val PROPERTY_SETUP = "property_setup"
    const val MAIN_SHELL = "main_shell"
    const val ROOM_DETAIL = "room_detail/{roomId}"
    const val ADD_TENANT = "add_tenant/{roomId}/{bedId}"
    const val INVOICE_DETAIL = "invoice_detail/{invoiceId}"
    const val ELECTRICITY_BILLING = "electricity_billing"
    const val EXIT_SETTLEMENT = "exit_settlement/{tenancyId}/{tenantName}/{roomAndBed}"
    const val STAFF_SETTINGS = "staff_settings"

    const val TAB_HOME = "tab_home"
    const val TAB_ROOMS = "tab_rooms"
    const val TAB_RENT = "tab_rent"
    const val TAB_ISSUES = "tab_issues"

    fun roomDetail(roomId: String) = "room_detail/$roomId"
    fun addTenant(roomId: String, bedId: String) = "add_tenant/$roomId/$bedId"
    fun invoiceDetail(invoiceId: String) = "invoice_detail/$invoiceId"
    fun exitSettlement(tenancyId: String, tenantName: String, roomAndBed: String): String {
        val encName = java.net.URLEncoder.encode(tenantName, "UTF-8")
        val encRoom = java.net.URLEncoder.encode(roomAndBed, "UTF-8")
        return "exit_settlement/$tenancyId/$encName/$encRoom"
    }
}

@Composable
fun OwnerNavHost(
    authManager: StayLynfAuthManager,
    apiService: StayLynfApiService,
    database: StayLynfDatabase,
    syncCoordinator: SyncCoordinator,
    syncRepository: OwnerSyncRepository,
    pdfGenerator: StayLynfPdfGenerator,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val coroutineScope = rememberCoroutineScope()
    val roomsViewModel: RoomsViewModel = viewModel(
        factory = RoomsViewModel.Factory(database, syncRepository),
    )
    val ledgerViewModel: RentLedgerViewModel = viewModel(
        factory = RentLedgerViewModel.Factory(database, syncRepository),
    )

    // Session persistence: if Firebase already has a signed-in manager, route straight past Login
    val initialRoute = remember {
        if (authManager.isSignedIn) OwnerRoutes.MAIN_SHELL else OwnerRoutes.LOGIN
    }

    LaunchedEffect(Unit) {
        if (authManager.isSignedIn) {
            val localProps = database.propertyDao().observeProperties().first()
            if (localProps.isEmpty()) {
                navController.navigate(OwnerRoutes.PROPERTY_SETUP) {
                    popUpTo(OwnerRoutes.MAIN_SHELL) { inclusive = true }
                }
            }
        }
    }

    var initialMainTab by rememberSaveable { mutableStateOf(OwnerRoutes.TAB_HOME) }

    NavHost(
        navController = navController,
        startDestination = initialRoute,
        modifier = modifier,
    ) {
        composable(OwnerRoutes.LOGIN) {
            val authVm: ManagerAuthViewModel = viewModel(
                factory = ManagerAuthViewModel.Factory(authManager, apiService, database),
            )
            ManagerLoginRoute(
                viewModel = authVm,
                onAuthenticated = { destination ->
                    val target = when (destination) {
                        AuthDestination.MAIN_SHELL -> OwnerRoutes.MAIN_SHELL
                        AuthDestination.PROPERTY_SETUP -> OwnerRoutes.PROPERTY_SETUP
                    }
                    navController.navigate(target) {
                        popUpTo(OwnerRoutes.LOGIN) { inclusive = true }
                    }
                },
            )
        }

        composable(OwnerRoutes.PROPERTY_SETUP) {
            val vm: PropertySetupViewModel = viewModel(
                factory = PropertySetupViewModel.Factory(syncRepository),
            )
            PropertySetupRoute(
                viewModel = vm,
                onBack = {
                    // BUG-19: If PropertySetup is root after login, allow signing out instead of stranding user
                    if (!navController.popBackStack()) {
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) { database.clearAllTables() }
                            authManager.signOut()
                            navController.navigate(OwnerRoutes.LOGIN) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
                },
                onPropertySaved = {
                    // BUG-20: "Save & Add Rooms →" lands directly on Rooms tab
                    initialMainTab = OwnerRoutes.TAB_ROOMS
                    navController.navigate(OwnerRoutes.MAIN_SHELL) {
                        popUpTo(OwnerRoutes.LOGIN) { inclusive = true }
                    }
                },
            )
        }

        composable(OwnerRoutes.MAIN_SHELL) {
            OwnerMainShell(
                initialTab = initialMainTab,
                database = database,
                syncRepository = syncRepository,
                roomsViewModel = roomsViewModel,
                ledgerViewModel = ledgerViewModel,
                pdfGenerator = pdfGenerator,
                onOpenRoomDetail = { roomId ->
                    navController.navigate(OwnerRoutes.roomDetail(roomId))
                },
                onOpenAddTenant = { roomId, bedId ->
                    navController.navigate(OwnerRoutes.addTenant(roomId, bedId))
                },
                onOpenInvoiceDetail = { invoiceId ->
                    navController.navigate(OwnerRoutes.invoiceDetail(invoiceId))
                },
                onOpenMeterSplit = {
                    navController.navigate(OwnerRoutes.ELECTRICITY_BILLING)
                },
                onOpenSettings = {
                    navController.navigate(OwnerRoutes.STAFF_SETTINGS)
                },
            )
        }

        composable(OwnerRoutes.STAFF_SETTINGS) {
            StaffSettingsScreen(
                authManager = authManager,
                database = database,
                syncCoordinator = syncCoordinator,
                syncRepository = syncRepository,
                onBack = { navController.popBackStack() },
                onLogout = {
                    coroutineScope.launch {
                        // Wipe local Room cache on Sign Out so another account never sees stale PG data
                        withContext(Dispatchers.IO) {
                            database.clearAllTables()
                        }
                        authManager.signOut()
                        navController.navigate(OwnerRoutes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable(
            route = OwnerRoutes.ROOM_DETAIL,
            arguments = listOf(navArgument("roomId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
            val roomsState by roomsViewModel.uiState.collectAsStateWithLifecycle()
            val room = roomsState.allRooms.firstOrNull { it.id == roomId }
            if (room != null) {
                RoomDetailScreen(
                    room = room,
                    onBack = { navController.popBackStack() },
                    onLogMeterReading = { navController.navigate(OwnerRoutes.ELECTRICITY_BILLING) },
                    onAssignNewTenant = { bedId ->
                        navController.navigate(OwnerRoutes.addTenant(room.id, bedId))
                    },
                    onSettleExit = { bedId ->
                        val bed = room.beds.firstOrNull { it.id == bedId }
                        val tenantName = bed?.tenantName ?: "Tenant"
                        val tenancyId = bed?.tenancyId ?: "unknown"
                        navController.navigate(
                            OwnerRoutes.exitSettlement(tenancyId, tenantName, "${room.roomNumber} - ${bed?.label ?: "Bed"}"),
                        )
                    },
                    onMarkOnNotice = { bedId ->
                        roomsViewModel.markBedOnNotice(bedId)
                    },
                )
            }
        }

        composable(
            route = OwnerRoutes.ADD_TENANT,
            arguments = listOf(
                navArgument("roomId") { type = NavType.StringType },
                navArgument("bedId") { type = NavType.StringType },
            ),
        ) { backStackEntry ->
            val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
            val bedId = backStackEntry.arguments?.getString("bedId").orEmpty()
            val room = roomsViewModel.getRoomById(roomId)
            val bed = room?.beds?.firstOrNull { it.id == bedId }

            AddTenantScreen(
                roomNumber = room?.roomNumber ?: "Room",
                bedLabel = bed?.label ?: "Bed",
                defaultMonthlyRent = bed?.monthlyRent ?: room?.baseRent ?: 9500.0,
                onBack = { navController.popBackStack() },
                onSaveTenant = { name, phone, moveIn, rent, deposit, notice, kycUri ->
                    roomsViewModel.onboardTenant(
                        roomId = roomId,
                        bedId = bedId,
                        tenantName = name,
                        tenantPhone = phone,
                        moveInDate = moveIn,
                        monthlyRent = rent,
                        securityDeposit = deposit,
                        noticePeriodDays = notice,
                        kycPhotoUri = kycUri,
                    )
                },
                onDoneAfterInvite = { navController.popBackStack() },
            )
        }

        composable(
            route = OwnerRoutes.INVOICE_DETAIL,
            arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val invoiceId = backStackEntry.arguments?.getString("invoiceId").orEmpty()
            val ledgerState by ledgerViewModel.uiState.collectAsStateWithLifecycle()
            val invoice = ledgerState.invoices.firstOrNull { it.id == invoiceId }
            if (invoice != null) {
                InvoiceDetailScreen(
                    invoice = invoice,
                    propertyName = ledgerState.propertyName,
                    propertyAddress = ledgerState.propertyAddress,
                    pdfGenerator = pdfGenerator,
                    onBack = { navController.popBackStack() },
                    onRecordPayment = { amount, mode, note ->
                        ledgerViewModel.recordPayment(invoice.id, amount, mode, note)
                    },
                    onVerifyUpiPayment = { paymentId, approve ->
                        ledgerViewModel.verifyTenantUpiPayment(invoice.id, paymentId, approve)
                    },
                )
            }
        }

        composable(OwnerRoutes.ELECTRICITY_BILLING) {
            ElectricityBillingScreen(
                database = database,
                syncRepository = syncRepository,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = OwnerRoutes.EXIT_SETTLEMENT,
            arguments = listOf(
                navArgument("tenancyId") { type = NavType.StringType },
                navArgument("tenantName") { type = NavType.StringType },
                navArgument("roomAndBed") { type = NavType.StringType },
            ),
        ) { backStackEntry ->
            val tenancyId = backStackEntry.arguments?.getString("tenancyId").orEmpty()
            val tenantName = java.net.URLDecoder.decode(
                backStackEntry.arguments?.getString("tenantName") ?: "Tenant",
                "UTF-8",
            )
            val roomAndBed = java.net.URLDecoder.decode(
                backStackEntry.arguments?.getString("roomAndBed") ?: "Room",
                "UTF-8",
            )
            ExitSettlementScreen(
                database = database,
                syncRepository = syncRepository,
                tenancyId = tenancyId,
                tenantName = tenantName,
                roomAndBed = roomAndBed,
                pdfGenerator = pdfGenerator,
                onBack = { navController.popBackStack() },
                onFinalized = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun OwnerMainShell(
    initialTab: String = OwnerRoutes.TAB_HOME,
    database: StayLynfDatabase,
    syncRepository: OwnerSyncRepository,
    roomsViewModel: RoomsViewModel,
    ledgerViewModel: RentLedgerViewModel,
    pdfGenerator: StayLynfPdfGenerator,
    onOpenRoomDetail: (roomId: String) -> Unit,
    onOpenAddTenant: (roomId: String, bedId: String) -> Unit,
    onOpenInvoiceDetail: (invoiceId: String) -> Unit,
    onOpenMeterSplit: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val destinations = remember {
        persistentListOf(
            BottomNavDestination(
                route = OwnerRoutes.TAB_HOME,
                label = "Home",
                icon = Icons.Outlined.Home,
                selectedIcon = Icons.Filled.Home,
            ),
            BottomNavDestination(
                route = OwnerRoutes.TAB_ROOMS,
                label = "Rooms",
                icon = Icons.Outlined.MeetingRoom,
                selectedIcon = Icons.Filled.MeetingRoom,
            ),
            BottomNavDestination(
                route = OwnerRoutes.TAB_RENT,
                label = "Rent",
                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                selectedIcon = Icons.AutoMirrored.Filled.ReceiptLong,
            ),
            BottomNavDestination(
                route = OwnerRoutes.TAB_ISSUES,
                label = "Issues",
                icon = Icons.Outlined.Build,
                selectedIcon = Icons.Filled.Build,
            ),
        )
    }

    var currentTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            StayLynfBottomBar(
                destinations = destinations,
                currentRoute = currentTab,
                onSelect = { currentTab = it.route },
            )
        },
    ) { innerPadding ->
        val bottomPadModifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        when (currentTab) {
            OwnerRoutes.TAB_HOME -> {
                val dashboardVm: OwnerDashboardViewModel = viewModel(
                    factory = OwnerDashboardViewModel.Factory(database, syncRepository),
                )
                OwnerDashboardRoute(
                    viewModel = dashboardVm,
                    onOpenSettings = onOpenSettings,
                    onOpenRentLedger = { currentTab = OwnerRoutes.TAB_RENT },
                    onOpenRooms = { currentTab = OwnerRoutes.TAB_ROOMS },
                    onOpenIssues = { currentTab = OwnerRoutes.TAB_ISSUES },
                    modifier = bottomPadModifier,
                )
            }
            OwnerRoutes.TAB_ROOMS -> {
                RoomsRoute(
                    viewModel = roomsViewModel,
                    onRoomClick = onOpenRoomDetail,
                    onAddTenantClick = onOpenAddTenant,
                    modifier = bottomPadModifier,
                )
            }
            OwnerRoutes.TAB_RENT -> {
                RentLedgerRoute(
                    viewModel = ledgerViewModel,
                    pdfGenerator = pdfGenerator,
                    onOpenMeterSplit = onOpenMeterSplit,
                    onOpenInvoiceDetail = onOpenInvoiceDetail,
                    modifier = bottomPadModifier,
                )
            }
            else -> {
                IssuesAndNoticesScreen(
                    database = database,
                    syncRepository = syncRepository,
                    modifier = bottomPadModifier,
                )
            }
        }
    }
}
