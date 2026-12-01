package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.FoodCategory
import com.example.data.local.IssueLineRequest
import com.example.data.local.MovementType
import com.example.data.local.OrderLineInput
import com.example.data.local.PurchaseOrderStatus
import com.example.data.local.PurchaseOrderWithLines
import com.example.data.local.StockMovementEntity
import com.example.data.repository.DashboardSummary
import com.example.data.repository.FoodInventoryItem
import com.example.data.repository.InventoryRepository
import com.example.data.repository.StockHealth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class AppTab(val title: String) {
    OVERVIEW("Tổng quan"),
    INVENTORY("Kho hàng"),
    ORDERS("Đặt & Nhận"),
    LEDGER("Xuất & Sổ")
}

enum class StockFilter(val label: String) {
    ALL("Tất cả"),
    BELOW_THRESHOLD("Dưới định mức"),
    OUT_OF_STOCK("Hết hàng"),
    HEALTHY("Đủ tồn")
}

enum class OrderFilter(val label: String) {
    OPEN("Chờ nhận"),
    COMPLETED("Đã nhận đủ"),
    ALL("Tất cả")
}

enum class LedgerFilter(val label: String) {
    ALL("Tất cả"),
    INBOUND("Nhập kho"),
    OUTBOUND("Xuất sử dụng"),
    WASTE("Hao hụt"),
    ADJUSTMENT("Kiểm kê")
}

data class InventoryUiState(
    val activeTab: AppTab = AppTab.OVERVIEW,
    val items: List<FoodInventoryItem> = emptyList(),
    val purchaseOrders: List<PurchaseOrderWithLines> = emptyList(),
    val movements: List<StockMovementEntity> = emptyList(),
    val summary: DashboardSummary = DashboardSummary(),
    val searchQuery: String = "",
    val selectedCategory: FoodCategory? = null,
    val stockFilter: StockFilter = StockFilter.ALL,
    val orderFilter: OrderFilter = OrderFilter.OPEN,
    val ledgerFilter: LedgerFilter = LedgerFilter.ALL,
    val selectedFoodDetailId: Long? = null,
    val selectedOrderDetailId: Long? = null,
    val showFoodEditor: Boolean = false,
    val editingFoodItem: FoodInventoryItem? = null,
    val showCreateOrderSheet: Boolean = false,
    val createOrderPreselectLowStock: Boolean = false,
    val createOrderSingleItemId: Long? = null,
    val showIssueStockSheet: Boolean = false,
    val issuePreselectItemId: Long? = null,
    val adjustStockItem: FoodInventoryItem? = null,
    val snackbarMessage: String? = null,
    val isBusy: Boolean = false
) {
    val filteredItems: List<FoodInventoryItem>
        get() = items.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.name.contains(searchQuery, ignoreCase = true) ||
                item.supplierName.contains(searchQuery, ignoreCase = true)
            val matchesCategory = selectedCategory == null || item.category == selectedCategory
            val matchesHealth = when (stockFilter) {
                StockFilter.ALL -> true
                StockFilter.BELOW_THRESHOLD -> item.health != StockHealth.HEALTHY
                StockFilter.OUT_OF_STOCK -> item.health == StockHealth.OUT_OF_STOCK
                StockFilter.HEALTHY -> item.health == StockHealth.HEALTHY
            }
            matchesQuery && matchesCategory && matchesHealth
        }

    val filteredOrders: List<PurchaseOrderWithLines>
        get() = purchaseOrders.filter { po ->
            val status = PurchaseOrderStatus.fromRaw(po.order.status)
            when (orderFilter) {
                OrderFilter.OPEN -> status == PurchaseOrderStatus.PENDING || status == PurchaseOrderStatus.PARTIAL
                OrderFilter.COMPLETED -> status == PurchaseOrderStatus.COMPLETED
                OrderFilter.ALL -> true
            }
        }

    val filteredMovements: List<StockMovementEntity>
        get() = movements.filter { mv ->
            val type = MovementType.fromRaw(mv.type)
            when (ledgerFilter) {
                LedgerFilter.ALL -> true
                LedgerFilter.INBOUND -> type == MovementType.INBOUND
                LedgerFilter.OUTBOUND -> type == MovementType.OUTBOUND
                LedgerFilter.WASTE -> type == MovementType.WASTE
                LedgerFilter.ADJUSTMENT -> type == MovementType.ADJUSTMENT
            }
        }

    val selectedFoodDetail: FoodInventoryItem?
        get() = selectedFoodDetailId?.let { id -> items.firstOrNull { it.id == id } }

    val selectedOrderDetail: PurchaseOrderWithLines?
        get() = selectedOrderDetailId?.let { id -> purchaseOrders.firstOrNull { it.order.id == id } }
}

private data class FilterState(
    val activeTab: AppTab = AppTab.OVERVIEW,
    val searchQuery: String = "",
    val selectedCategory: FoodCategory? = null,
    val stockFilter: StockFilter = StockFilter.ALL,
    val orderFilter: OrderFilter = OrderFilter.OPEN,
    val ledgerFilter: LedgerFilter = LedgerFilter.ALL
)

private data class ModalState(
    val selectedFoodDetailId: Long? = null,
    val selectedOrderDetailId: Long? = null,
    val showFoodEditor: Boolean = false,
    val editingFoodItem: FoodInventoryItem? = null,
    val showCreateOrderSheet: Boolean = false,
    val createOrderPreselectLowStock: Boolean = false,
    val createOrderSingleItemId: Long? = null,
    val showIssueStockSheet: Boolean = false,
    val issuePreselectItemId: Long? = null,
    val adjustStockItem: FoodInventoryItem? = null,
    val snackbarMessage: String? = null,
    val isBusy: Boolean = false
)

class InventoryViewModel(
    private val repository: InventoryRepository
) : ViewModel() {

    private val filterState = MutableStateFlow(FilterState())
    private val modalState = MutableStateFlow(ModalState())

    val uiState: StateFlow<InventoryUiState> = combine(
        repository.inventoryItemsFlow,
        repository.purchaseOrdersFlow,
        repository.movementsFlow,
        filterState,
        modalState
    ) { items, orders, movements, filters, modals ->
        val startOfDayMillis = startOfTodayMillis()
        val outOfStock = items.count { it.health == StockHealth.OUT_OF_STOCK }
        val belowThreshold = items.count { it.health == StockHealth.BELOW_THRESHOLD }
        val healthy = items.count { it.health == StockHealth.HEALTHY }
        val openOrders = orders.count {
            val st = PurchaseOrderStatus.fromRaw(it.order.status)
            st == PurchaseOrderStatus.PENDING || st == PurchaseOrderStatus.PARTIAL
        }
        val unOrderedLow = items.count { it.needsImmediateOrder }
        val todayIn = movements.count {
            it.timestamp >= startOfDayMillis && MovementType.fromRaw(it.type) == MovementType.INBOUND
        }
        val todayOut = movements.count {
            it.timestamp >= startOfDayMillis && (
                MovementType.fromRaw(it.type) == MovementType.OUTBOUND ||
                    MovementType.fromRaw(it.type) == MovementType.WASTE
                )
        }

        InventoryUiState(
            activeTab = filters.activeTab,
            items = items,
            purchaseOrders = orders,
            movements = movements,
            summary = DashboardSummary(
                totalItems = items.size,
                outOfStockCount = outOfStock,
                belowThresholdCount = belowThreshold,
                healthyCount = healthy,
                openOrdersCount = openOrders,
                unOrderedLowStockCount = unOrderedLow,
                todayInboundCount = todayIn,
                todayOutboundCount = todayOut
            ),
            searchQuery = filters.searchQuery,
            selectedCategory = filters.selectedCategory,
            stockFilter = filters.stockFilter,
            orderFilter = filters.orderFilter,
            ledgerFilter = filters.ledgerFilter,
            selectedFoodDetailId = modals.selectedFoodDetailId,
            selectedOrderDetailId = modals.selectedOrderDetailId,
            showFoodEditor = modals.showFoodEditor,
            editingFoodItem = modals.editingFoodItem,
            showCreateOrderSheet = modals.showCreateOrderSheet,
            createOrderPreselectLowStock = modals.createOrderPreselectLowStock,
            createOrderSingleItemId = modals.createOrderSingleItemId,
            showIssueStockSheet = modals.showIssueStockSheet,
            issuePreselectItemId = modals.issuePreselectItemId,
            adjustStockItem = modals.adjustStockItem,
            snackbarMessage = modals.snackbarMessage,
            isBusy = modals.isBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = InventoryUiState()
    )

    fun selectTab(tab: AppTab) {
        filterState.value = filterState.value.copy(activeTab = tab)
    }

    fun updateSearchQuery(query: String) {
        filterState.value = filterState.value.copy(searchQuery = query)
    }

    fun selectCategory(category: FoodCategory?) {
        filterState.value = filterState.value.copy(selectedCategory = category)
    }

    fun selectStockFilter(filter: StockFilter) {
        filterState.value = filterState.value.copy(stockFilter = filter)
    }

    fun selectOrderFilter(filter: OrderFilter) {
        filterState.value = filterState.value.copy(orderFilter = filter)
    }

    fun selectLedgerFilter(filter: LedgerFilter) {
        filterState.value = filterState.value.copy(ledgerFilter = filter)
    }

    fun navigateToLowStockInventory() {
        filterState.value = filterState.value.copy(
            activeTab = AppTab.INVENTORY,
            stockFilter = StockFilter.BELOW_THRESHOLD
        )
    }

    fun openFoodDetail(itemId: Long?) {
        modalState.value = modalState.value.copy(selectedFoodDetailId = itemId)
    }

    fun openOrderDetail(orderId: Long?) {
        modalState.value = modalState.value.copy(selectedOrderDetailId = orderId)
    }

    fun openFoodEditor(item: FoodInventoryItem? = null) {
        modalState.value = modalState.value.copy(
            showFoodEditor = true,
            editingFoodItem = item
        )
    }

    fun closeFoodEditor() {
        modalState.value = modalState.value.copy(
            showFoodEditor = false,
            editingFoodItem = null
        )
    }

    fun openCreateOrderSheet(preselectLowStock: Boolean = false, singleItemId: Long? = null) {
        modalState.value = modalState.value.copy(
            showCreateOrderSheet = true,
            createOrderPreselectLowStock = preselectLowStock,
            createOrderSingleItemId = singleItemId
        )
    }

    fun closeCreateOrderSheet() {
        modalState.value = modalState.value.copy(
            showCreateOrderSheet = false,
            createOrderPreselectLowStock = false,
            createOrderSingleItemId = null
        )
    }

    fun openIssueStockSheet(preselectItemId: Long? = null) {
        modalState.value = modalState.value.copy(
            showIssueStockSheet = true,
            issuePreselectItemId = preselectItemId
        )
    }

    fun closeIssueStockSheet() {
        modalState.value = modalState.value.copy(
            showIssueStockSheet = false,
            issuePreselectItemId = null
        )
    }

    fun openAdjustStockSheet(item: FoodInventoryItem?) {
        modalState.value = modalState.value.copy(adjustStockItem = item)
    }

    fun clearSnackbar() {
        modalState.value = modalState.value.copy(snackbarMessage = null)
    }

    fun saveFoodItem(
        id: Long?,
        name: String,
        category: FoodCategory,
        unit: String,
        currentStock: Double,
        minThreshold: Double,
        targetStock: Double,
        supplierName: String,
        notes: String
    ) {
        viewModelScope.launch {
            modalState.value = modalState.value.copy(isBusy = true)
            val result = repository.saveFoodItem(
                id = id,
                name = name,
                category = category,
                unit = unit,
                currentStock = currentStock,
                minThreshold = minThreshold,
                targetStock = targetStock,
                supplierName = supplierName,
                notes = notes
            )
            modalState.value = if (result.isSuccess) {
                modalState.value.copy(
                    isBusy = false,
                    showFoodEditor = false,
                    editingFoodItem = null,
                    snackbarMessage = if (id == null) "Đã thêm thực phẩm vào kho." else "Đã cập nhật định mức & thông tin."
                )
            } else {
                modalState.value.copy(
                    isBusy = false,
                    snackbarMessage = result.exceptionOrNull()?.message ?: "Không thể lưu mặt hàng."
                )
            }
        }
    }

    fun deleteFoodItem(id: Long) {
        viewModelScope.launch {
            val result = repository.deleteFoodItem(id)
            modalState.value = if (result.isSuccess) {
                modalState.value.copy(
                    selectedFoodDetailId = null,
                    snackbarMessage = "Đã xoá mặt hàng khỏi kho."
                )
            } else {
                modalState.value.copy(
                    snackbarMessage = result.exceptionOrNull()?.message ?: "Xoá mặt hàng thất bại."
                )
            }
        }
    }

    fun createPurchaseOrder(
        supplierName: String,
        note: String,
        expectedDaysOffset: Int,
        lines: List<OrderLineInput>
    ) {
        viewModelScope.launch {
            modalState.value = modalState.value.copy(isBusy = true)
            val result = repository.createPurchaseOrder(supplierName, note, expectedDaysOffset, lines)
            modalState.value = if (result.isSuccess) {
                filterState.value = filterState.value.copy(
                    activeTab = AppTab.ORDERS,
                    orderFilter = OrderFilter.OPEN
                )
                modalState.value.copy(
                    isBusy = false,
                    showCreateOrderSheet = false,
                    createOrderPreselectLowStock = false,
                    createOrderSingleItemId = null,
                    snackbarMessage = "Đã tạo đơn đặt hàng mới thành công."
                )
            } else {
                modalState.value.copy(
                    isBusy = false,
                    snackbarMessage = result.exceptionOrNull()?.message ?: "Không thể tạo đơn đặt hàng."
                )
            }
        }
    }

    fun receiveOrderLines(
        orderId: Long,
        receivedAdditions: Map<Long, Double>,
        note: String
    ) {
        viewModelScope.launch {
            modalState.value = modalState.value.copy(isBusy = true)
            val result = repository.receiveOrderLines(orderId, receivedAdditions, note)
            modalState.value = if (result.isSuccess) {
                modalState.value.copy(
                    isBusy = false,
                    selectedOrderDetailId = null,
                    snackbarMessage = "Đã nhập hàng vào kho & cập nhật tồn kho."
                )
            } else {
                modalState.value.copy(
                    isBusy = false,
                    snackbarMessage = result.exceptionOrNull()?.message ?: "Nhận hàng thất bại."
                )
            }
        }
    }

    fun cancelPurchaseOrder(orderId: Long) {
        viewModelScope.launch {
            val result = repository.cancelPurchaseOrder(orderId)
            modalState.value = if (result.isSuccess) {
                modalState.value.copy(
                    selectedOrderDetailId = null,
                    snackbarMessage = "Đã huỷ đơn đặt hàng."
                )
            } else {
                modalState.value.copy(
                    snackbarMessage = result.exceptionOrNull()?.message ?: "Huỷ đơn thất bại."
                )
            }
        }
    }

    fun issueStockBatch(
        requests: List<IssueLineRequest>,
        movementType: MovementType,
        destination: String,
        note: String
    ) {
        viewModelScope.launch {
            modalState.value = modalState.value.copy(isBusy = true)
            val result = repository.issueStockBatch(requests, movementType, destination, note)
            modalState.value = if (result.isSuccess) {
                modalState.value.copy(
                    isBusy = false,
                    showIssueStockSheet = false,
                    issuePreselectItemId = null,
                    snackbarMessage = "Đã xuất kho và cập nhật số lượng còn lại."
                )
            } else {
                modalState.value.copy(
                    isBusy = false,
                    snackbarMessage = result.exceptionOrNull()?.message ?: "Xuất kho thất bại."
                )
            }
        }
    }

    fun directStockIn(
        foodItemId: Long,
        quantity: Double,
        reference: String,
        note: String
    ) {
        viewModelScope.launch {
            val result = repository.directStockIn(foodItemId, quantity, reference, note)
            modalState.value = if (result.isSuccess) {
                modalState.value.copy(
                    adjustStockItem = null,
                    snackbarMessage = "Đã nhập bổ sung vào kho."
                )
            } else {
                modalState.value.copy(
                    snackbarMessage = result.exceptionOrNull()?.message ?: "Nhập kho thất bại."
                )
            }
        }
    }

    fun adjustStockCount(
        foodItemId: Long,
        actualStock: Double,
        note: String
    ) {
        viewModelScope.launch {
            val result = repository.adjustStockCount(foodItemId, actualStock, note)
            modalState.value = if (result.isSuccess) {
                modalState.value.copy(
                    adjustStockItem = null,
                    snackbarMessage = "Đã cập nhật kiểm kê tồn kho."
                )
            } else {
                modalState.value.copy(
                    snackbarMessage = result.exceptionOrNull()?.message ?: "Kiểm kê thất bại."
                )
            }
        }
    }

    fun seedSampleData() {
        viewModelScope.launch {
            val result = repository.seedSampleKitchenData()
            modalState.value = modalState.value.copy(
                snackbarMessage = if (result.isSuccess) {
                    "Đã nạp dữ liệu mẫu nhà bếp."
                } else {
                    "Không thể nạp dữ liệu mẫu."
                }
            )
        }
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    class Factory(private val repository: InventoryRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return InventoryViewModel(repository) as T
        }
    }
}
