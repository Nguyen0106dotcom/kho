package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AppDatabase
import com.example.data.repository.InventoryRepository
import com.example.ui.screens.FoodItemDetailScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PurchaseOrderDetailScreen
import com.example.ui.screens.PurchaseOrdersScreen
import com.example.ui.sheets.AdjustOrDirectInSheet
import com.example.ui.sheets.CreatePurchaseOrderSheet
import com.example.ui.sheets.FoodItemEditorSheet
import com.example.ui.sheets.IssueStockSheet
import com.example.ui.theme.KhoThucPhamTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.InventoryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KhoThucPhamTheme {
                KhoThucPhamApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhoThucPhamApp() {
    val context = LocalContext.current
    val viewModel: InventoryViewModel = viewModel(
        factory = remember(context.applicationContext) {
            val db = AppDatabase.getInstance(context.applicationContext)
            InventoryViewModel.Factory(InventoryRepository(db.inventoryDao()))
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val selectedFood = uiState.selectedFoodDetail
    val selectedOrder = uiState.selectedOrderDetail

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        val isWideScreen = maxWidth >= 700.dp

        when {
            selectedOrder != null -> {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 760.dp)) {
                            PurchaseOrderDetailScreen(
                                po = selectedOrder,
                                onBack = { viewModel.openOrderDetail(null) },
                                onReceiveLines = { additions, note ->
                                    viewModel.receiveOrderLines(selectedOrder.order.id, additions, note)
                                },
                                onCancelOrder = {
                                    viewModel.cancelPurchaseOrder(selectedOrder.order.id)
                                }
                            )
                        }
                    }
                }
            }

            selectedFood != null -> {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 760.dp)) {
                            FoodItemDetailScreen(
                                item = selectedFood,
                                itemMovements = uiState.movements.filter { it.foodItemId == selectedFood.id },
                                onBack = { viewModel.openFoodDetail(null) },
                                onEdit = { viewModel.openFoodEditor(selectedFood) },
                                onIssue = { viewModel.openIssueStockSheet(selectedFood.id) },
                                onOrderMore = { viewModel.openCreateOrderSheet(singleItemId = selectedFood.id) },
                                onAdjustStock = { viewModel.openAdjustStockSheet(selectedFood) },
                                onDelete = { viewModel.deleteFoodItem(selectedFood.id) }
                            )
                        }
                    }
                }
            }

            else -> {
                val lowCount = uiState.summary.outOfStockCount + uiState.summary.belowThresholdCount
                val openOrderCount = uiState.summary.openOrdersCount

                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWideScreen) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = uiState.activeTab == tab
                                val badgeNum = tabBadgeCount(tab, lowCount, openOrderCount)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        TabIconWithBadge(
                                            icon = tabIcon(tab, selected),
                                            label = tab.title,
                                            badgeCount = badgeNum
                                        )
                                    },
                                    label = { Text(tab.title, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            if (uiState.activeTab != AppTab.OVERVIEW) {
                                CenterAlignedTopAppBar(
                                    title = {
                                        Text(
                                            text = when (uiState.activeTab) {
                                                AppTab.OVERVIEW -> "Kho Thực Phẩm"
                                                AppTab.INVENTORY -> "Kho & Định mức tối thiểu"
                                                AppTab.ORDERS -> "Đặt hàng & Nhận hàng"
                                                AppTab.LEDGER -> "Xuất kho & Sổ đối soát"
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.background
                                    )
                                )
                            }
                        },
                        bottomBar = {
                            if (!isWideScreen) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 3.dp
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = uiState.activeTab == tab
                                        val badgeNum = tabBadgeCount(tab, lowCount, openOrderCount)
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                TabIconWithBadge(
                                                    icon = tabIcon(tab, selected),
                                                    label = tab.title,
                                                    badgeCount = badgeNum
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        },
                        floatingActionButton = {
                            when (uiState.activeTab) {
                                AppTab.INVENTORY -> ExtendedFloatingActionButton(
                                    onClick = { viewModel.openFoodEditor(null) },
                                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                    text = { Text("Thêm thực phẩm") },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("fab_add_food")
                                )
                                AppTab.ORDERS -> if (uiState.items.isNotEmpty()) {
                                    ExtendedFloatingActionButton(
                                        onClick = {
                                            viewModel.openCreateOrderSheet(
                                                preselectLowStock = uiState.summary.unOrderedLowStockCount > 0
                                            )
                                        },
                                        icon = { Icon(Icons.Default.AddShoppingCart, contentDescription = null) },
                                        text = { Text("Đặt hàng mới") },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag("fab_create_order")
                                    )
                                }
                                AppTab.LEDGER -> if (uiState.items.any { it.currentStock > 0.0001 }) {
                                    ExtendedFloatingActionButton(
                                        onClick = { viewModel.openIssueStockSheet(null) },
                                        icon = { Icon(Icons.Default.Output, contentDescription = null) },
                                        text = { Text("Xuất sử dụng") },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag("fab_issue_stock")
                                    )
                                }
                                AppTab.OVERVIEW -> if (uiState.items.isNotEmpty()) {
                                    ExtendedFloatingActionButton(
                                        onClick = { viewModel.openFoodEditor(null) },
                                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                        text = { Text("Thêm mặt hàng") },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag("fab_overview_add_food")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(modifier = Modifier.widthIn(max = 840.dp)) {
                                when (uiState.activeTab) {
                                    AppTab.OVERVIEW -> OverviewScreen(
                                        uiState = uiState,
                                        onAddFood = { viewModel.openFoodEditor(null) },
                                        onSeedSample = { viewModel.seedSampleData() },
                                        onCreateOrderFromLowStock = {
                                            viewModel.openCreateOrderSheet(preselectLowStock = true)
                                        },
                                        onOrderSingleItem = { itemId ->
                                            viewModel.openCreateOrderSheet(singleItemId = itemId)
                                        },
                                        onOpenIssueStock = { viewModel.openIssueStockSheet(null) },
                                        onOpenFoodDetail = { itemId -> viewModel.openFoodDetail(itemId) },
                                        onNavigateTab = { tab -> viewModel.selectTab(tab) },
                                        onNavigateLowStock = { viewModel.navigateToLowStockInventory() }
                                    )

                                    AppTab.INVENTORY -> InventoryScreen(
                                        uiState = uiState,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onSelectCategory = viewModel::selectCategory,
                                        onSelectStockFilter = viewModel::selectStockFilter,
                                        onAddFood = { viewModel.openFoodEditor(null) },
                                        onSeedSample = { viewModel.seedSampleData() },
                                        onOpenDetail = { viewModel.openFoodDetail(it) },
                                        onEditThreshold = { viewModel.openFoodEditor(it) },
                                        onQuickIssue = { viewModel.openIssueStockSheet(it) },
                                        onQuickOrder = { viewModel.openCreateOrderSheet(singleItemId = it) },
                                        onAuditStock = { viewModel.openAdjustStockSheet(it) }
                                    )

                                    AppTab.ORDERS -> PurchaseOrdersScreen(
                                        uiState = uiState,
                                        onSelectOrderFilter = viewModel::selectOrderFilter,
                                        onOpenOrderDetail = { viewModel.openOrderDetail(it) },
                                        onCreateOrderFromLowStock = {
                                            viewModel.openCreateOrderSheet(preselectLowStock = true)
                                        },
                                        onCreateEmptyOrder = {
                                            viewModel.openCreateOrderSheet(preselectLowStock = false)
                                        }
                                    )

                                    AppTab.LEDGER -> LedgerScreen(
                                        uiState = uiState,
                                        onSelectLedgerFilter = viewModel::selectLedgerFilter,
                                        onOpenIssueStock = { viewModel.openIssueStockSheet(null) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Bottom Sheets
    if (uiState.showFoodEditor) {
        FoodItemEditorSheet(
            editingItem = uiState.editingFoodItem,
            onDismiss = viewModel::closeFoodEditor,
            onSave = viewModel::saveFoodItem
        )
    }

    if (uiState.showCreateOrderSheet) {
        CreatePurchaseOrderSheet(
            items = uiState.items,
            preselectLowStock = uiState.createOrderPreselectLowStock,
            singleItemId = uiState.createOrderSingleItemId,
            onDismiss = viewModel::closeCreateOrderSheet,
            onCreateOrder = viewModel::createPurchaseOrder
        )
    }

    if (uiState.showIssueStockSheet) {
        IssueStockSheet(
            items = uiState.items,
            preselectItemId = uiState.issuePreselectItemId,
            onDismiss = viewModel::closeIssueStockSheet,
            onIssueStock = viewModel::issueStockBatch
        )
    }

    uiState.adjustStockItem?.let { item ->
        AdjustOrDirectInSheet(
            item = item,
            onDismiss = { viewModel.openAdjustStockSheet(null) },
            onDirectIn = { qty, ref, note ->
                viewModel.directStockIn(item.id, qty, ref, note)
            },
            onAdjustCount = { actual, note ->
                viewModel.adjustStockCount(item.id, actual, note)
            }
        )
    }
}

private fun tabBadgeCount(tab: AppTab, lowCount: Int, openOrderCount: Int): Int {
    return when (tab) {
        AppTab.INVENTORY -> lowCount
        AppTab.ORDERS -> openOrderCount
        else -> 0
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean): ImageVector {
    return when (tab) {
        AppTab.OVERVIEW -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
        AppTab.INVENTORY -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
        AppTab.ORDERS -> if (selected) Icons.Filled.LocalShipping else Icons.Outlined.LocalShipping
        AppTab.LEDGER -> if (selected) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong
    }
}

@Composable
private fun TabIconWithBadge(
    icon: ImageVector,
    label: String,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}
