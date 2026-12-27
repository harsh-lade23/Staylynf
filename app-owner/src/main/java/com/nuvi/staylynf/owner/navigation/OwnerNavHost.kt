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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.designsystem.component.BottomNavDestination
import com.nuvi.staylynf.core.designsystem.component.StayLynfBottomBar
import com.nuvi.staylynf.owner.ui.auth.ManagerLoginScreen
import com.nuvi.staylynf.owner.ui.dashboard.OwnerDashboardRoute
import com.nuvi.staylynf.owner.ui.dashboard.OwnerDashboardViewModel
import com.nuvi.staylynf.owner.ui.onboarding.PropertySetupRoute
import com.nuvi.staylynf.owner.ui.onboarding.PropertySetupViewModel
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

    const val TAB_HOME = "tab_home"
    const val TAB_ROOMS = "tab_rooms"
    const val TAB_RENT = "tab_rent"
    const val TAB_ISSUES = "tab_issues"

    fun roomDetail(roomId: String) = "room_detail/$roomId"
    fun addTenant(roomId: String, bedId: String) = "add_tenant/$roomId/$bedId"
}

@Composable
fun OwnerNavHost(
    database: StayLynfDatabase,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    // Shared RoomsViewModel across Rooms tab, RoomDetail, and AddTenant for instant state sync
    val roomsViewModel: RoomsViewModel = viewModel(
        factory = RoomsViewModel.Factory(database),
    )

    NavHost(
        navController = navController,
        startDestination = OwnerRoutes.LOGIN,
        modifier = modifier,
    ) {
        composable(OwnerRoutes.LOGIN) {
            ManagerLoginScreen(
                onSendOtp = { navController.navigate(OwnerRoutes.PROPERTY_SETUP) },
                onContinueWithGoogle = { navController.navigate(OwnerRoutes.PROPERTY_SETUP) },
            )
        }

        composable(OwnerRoutes.PROPERTY_SETUP) {
            val vm: PropertySetupViewModel = viewModel(
                factory = PropertySetupViewModel.Factory(database),
            )
            PropertySetupRoute(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onPropertySaved = {
                    navController.navigate(OwnerRoutes.MAIN_SHELL) {
                        popUpTo(OwnerRoutes.LOGIN) { inclusive = true }
                    }
                },
            )
        }

        composable(OwnerRoutes.MAIN_SHELL) {
            OwnerMainShell(
                database = database,
                roomsViewModel = roomsViewModel,
                onOpenRoomDetail = { roomId ->
                    navController.navigate(OwnerRoutes.roomDetail(roomId))
                },
                onOpenAddTenant = { roomId, bedId ->
                    navController.navigate(OwnerRoutes.addTenant(roomId, bedId))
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
                    onLogMeterReading = { /* Wired in Step 3.4 */ },
                    onAssignNewTenant = { bedId ->
                        navController.navigate(OwnerRoutes.addTenant(room.id, bedId))
                    },
                    onSettleExit = { /* Wired in Step 3.4 */ },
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
                onSaveTenant = { name, phone, moveIn, rent, deposit, notice ->
                    roomsViewModel.onboardTenant(
                        roomId = roomId,
                        bedId = bedId,
                        tenantName = name,
                        tenantPhone = phone,
                        moveInDate = moveIn,
                        monthlyRent = rent,
                        securityDeposit = deposit,
                        noticePeriodDays = notice,
                    )
                },
                onDoneAfterInvite = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun OwnerMainShell(
    database: StayLynfDatabase,
    roomsViewModel: RoomsViewModel,
    onOpenRoomDetail: (roomId: String) -> Unit,
    onOpenAddTenant: (roomId: String, bedId: String) -> Unit,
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

    var currentTab by rememberSaveable { mutableStateOf(OwnerRoutes.TAB_HOME) }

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
                    factory = OwnerDashboardViewModel.Factory(database),
                )
                OwnerDashboardRoute(
                    viewModel = dashboardVm,
                    onOpenSettings = { /* Wired in Step 3.5 */ },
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
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Tab: $currentTab",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "Rent Ledger & Issues coming in Steps 3.4 – 3.5",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
