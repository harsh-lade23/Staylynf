package com.nuvi.staylynf.tenant.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nuvi.staylynf.core.auth.StayLynfAuthManager
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.designsystem.component.BottomNavDestination
import com.nuvi.staylynf.core.designsystem.component.StayLynfBottomBar
import com.nuvi.staylynf.core.pdf.StayLynfPdfGenerator
import com.nuvi.staylynf.tenant.data.TenantSyncRepository
import com.nuvi.staylynf.tenant.ui.bills.ResidentBillsScreen
import com.nuvi.staylynf.tenant.ui.home.ResidentHomeRoute
import com.nuvi.staylynf.tenant.ui.home.ResidentHomeViewModel
import com.nuvi.staylynf.tenant.ui.home.ResidentInvoiceUi
import com.nuvi.staylynf.tenant.ui.issues.ResidentIssuesScreen
import com.nuvi.staylynf.tenant.ui.join.ResidentJoinPgRoute
import com.nuvi.staylynf.tenant.ui.join.ResidentJoinViewModel
import com.nuvi.staylynf.tenant.ui.profile.ResidentMyPgScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first

object TenantRoutes {
    const val JOIN_PG = "join_pg"
    const val MAIN_SHELL = "main_shell"

    const val TAB_HOME = "tab_home"
    const val TAB_BILLS = "tab_bills"
    const val TAB_ISSUES = "tab_issues"
    const val TAB_MY_PG = "tab_my_pg"
}

@Composable
fun TenantNavHost(
    authManager: StayLynfAuthManager,
    database: StayLynfDatabase,
    syncRepository: TenantSyncRepository,
    pdfGenerator: StayLynfPdfGenerator,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()

    val initialRoute = remember {
        if (authManager.isSignedIn) TenantRoutes.MAIN_SHELL else TenantRoutes.JOIN_PG
    }

    LaunchedEffect(Unit) {
        if (authManager.isSignedIn) {
            val activeStay = database.propertyDao().observeActiveResidentStay().first()
            if (activeStay == null) {
                navController.navigate(TenantRoutes.JOIN_PG) {
                    popUpTo(TenantRoutes.MAIN_SHELL) { inclusive = true }
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = initialRoute,
        modifier = modifier,
    ) {
        composable(TenantRoutes.JOIN_PG) {
            val vm: ResidentJoinViewModel = viewModel(
                factory = ResidentJoinViewModel.Factory(authManager, syncRepository),
            )
            ResidentJoinPgRoute(
                viewModel = vm,
                onJoined = {
                    navController.navigate(TenantRoutes.MAIN_SHELL) {
                        popUpTo(TenantRoutes.JOIN_PG) { inclusive = true }
                    }
                },
            )
        }

        composable(TenantRoutes.MAIN_SHELL) {
            TenantMainShell(
                authManager = authManager,
                database = database,
                syncRepository = syncRepository,
                pdfGenerator = pdfGenerator,
                onLoggedOut = {
                    navController.navigate(TenantRoutes.JOIN_PG) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }
    }
}

@Composable
private fun TenantMainShell(
    authManager: StayLynfAuthManager,
    database: StayLynfDatabase,
    syncRepository: TenantSyncRepository,
    pdfGenerator: StayLynfPdfGenerator,
    onLoggedOut: () -> Unit,
) {
    val destinations = remember {
        persistentListOf(
            BottomNavDestination(
                route = TenantRoutes.TAB_HOME,
                label = "Home",
                icon = Icons.Outlined.Home,
                selectedIcon = Icons.Filled.Home,
            ),
            BottomNavDestination(
                route = TenantRoutes.TAB_BILLS,
                label = "Bills",
                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                selectedIcon = Icons.AutoMirrored.Filled.ReceiptLong,
            ),
            BottomNavDestination(
                route = TenantRoutes.TAB_ISSUES,
                label = "Issues",
                icon = Icons.Outlined.Build,
                selectedIcon = Icons.Filled.Build,
            ),
            BottomNavDestination(
                route = TenantRoutes.TAB_MY_PG,
                label = "My PG",
                icon = Icons.Outlined.Person,
                selectedIcon = Icons.Filled.Person,
            ),
        )
    }

    var currentTab by rememberSaveable { mutableStateOf(TenantRoutes.TAB_HOME) }
    var pendingPayInvoice by remember { mutableStateOf<ResidentInvoiceUi?>(null) }
    val homeViewModel: ResidentHomeViewModel = viewModel(
        factory = ResidentHomeViewModel.Factory(database, syncRepository),
    )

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
        val tabModifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        when (currentTab) {
            TenantRoutes.TAB_HOME -> ResidentHomeRoute(
                viewModel = homeViewModel,
                onOpenBills = { currentTab = TenantRoutes.TAB_BILLS },
                onOpenPayUpi = { invoice ->
                    pendingPayInvoice = invoice
                    currentTab = TenantRoutes.TAB_BILLS
                },
                onOpenIssues = { currentTab = TenantRoutes.TAB_ISSUES },
                modifier = tabModifier,
            )
            TenantRoutes.TAB_BILLS -> ResidentBillsScreen(
                viewModel = homeViewModel,
                pdfGenerator = pdfGenerator,
                initialPayInvoice = pendingPayInvoice,
                onClearInitialPayInvoice = { pendingPayInvoice = null },
                modifier = tabModifier,
            )
            TenantRoutes.TAB_ISSUES -> ResidentIssuesScreen(
                database = database,
                syncRepository = syncRepository,
                modifier = tabModifier,
            )
            else -> ResidentMyPgScreen(
                authManager = authManager,
                database = database,
                syncRepository = syncRepository,
                onLoggedOut = onLoggedOut,
                modifier = tabModifier,
            )
        }
    }
}
