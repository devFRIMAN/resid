package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.OrdersAndLogsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.ResidBanViewModel
import kotlinx.coroutines.launch

private data class NavItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    NavItem(
        tab = AppTab.DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_tab_dashboard"
    ),
    NavItem(
        tab = AppTab.ORDERS_AND_LOGS,
        labelRes = R.string.nav_orders_logs,
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_tab_orders_logs"
    ),
    NavItem(
        tab = AppTab.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
)

@Composable
fun ResidBanApp(
    viewModel: ResidBanViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    var ordersLogsInitialSegment by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back button returns to Dashboard from secondary tabs
    BackHandler(enabled = selectedTab != AppTab.DASHBOARD) {
        viewModel.selectTab(AppTab.DASHBOARD)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 640.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        navItems.forEach { item ->
                            val isSelected = selectedTab == item.tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        navItems.forEach { item ->
                            val isSelected = selectedTab == item.tab
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        AppTab.DASHBOARD -> {
                            DashboardScreen(
                                uiState = uiState,
                                onSenderChange = viewModel::updateSenderInput,
                                onBodyChange = viewModel::updateBodyInput,
                                onPasteClipboard = viewModel::pasteFromClipboard,
                                onClearComposer = viewModel::clearComposer,
                                onSubmitSms = viewModel::submitComposerSms,
                                onRetryLog = viewModel::retrySmsLog,
                                onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                                onOpenAllLogs = {
                                    ordersLogsInitialSegment = 1
                                    viewModel.selectTab(AppTab.ORDERS_AND_LOGS)
                                }
                            )
                        }
                        AppTab.ORDERS_AND_LOGS -> {
                            OrdersAndLogsScreen(
                                uiState = uiState,
                                initialSegment = ordersLogsInitialSegment,
                                onCreateOrder = viewModel::createOrder,
                                onEditOrderAmount = viewModel::editOrderAmount,
                                onRecheckOrder = viewModel::recheckOrderPayment,
                                onForceConfirmOrder = viewModel::forceConfirmOrder,
                                onCancelOrder = viewModel::cancelOrder,
                                onDeleteOrder = viewModel::deleteOrder,
                                onRetrySmsLog = viewModel::retrySmsLog,
                                onDeleteSmsLog = viewModel::deleteSmsLog,
                                onClearAllLogs = viewModel::clearAllSmsLogs,
                                onInvoiceCopied = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                        AppTab.SETTINGS -> {
                            SettingsScreen(
                                uiState = uiState,
                                onSaveSettings = viewModel::saveSettings,
                                onTestWebhook = viewModel::testWebhookConnection,
                                onGenerateSecret = viewModel::generateRandomSecretKey
                            )
                        }
                    }
                }
            }
        }
    }
}
