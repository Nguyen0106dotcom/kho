package com.example.data.repository

import com.example.data.local.FoodCategory
import com.example.data.local.FoodItemEntity
import com.example.data.local.InventoryDao
import com.example.data.local.IssueLineRequest
import com.example.data.local.MovementType
import com.example.data.local.OrderLineInput
import com.example.data.local.PurchaseOrderStatus
import com.example.data.local.PurchaseOrderWithLines
import com.example.data.local.StockMovementEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class StockHealth(val label: String) {
    OUT_OF_STOCK("Hết hàng"),
    BELOW_THRESHOLD("Dưới định mức"),
    HEALTHY("Đủ định mức")
}

data class FoodInventoryItem(
    val entity: FoodItemEntity,
    val pendingOrderQty: Double,
    val health: StockHealth,
    val suggestedReorderQty: Double,
    val thresholdRatio: Float
) {
    val id: Long get() = entity.id
    val name: String get() = entity.name
    val category: FoodCategory get() = FoodCategory.fromRaw(entity.category)
    val unit: String get() = entity.unit
    val currentStock: Double get() = entity.currentStock
    val minThreshold: Double get() = entity.minThreshold
    val targetStock: Double get() = entity.targetStock
    val supplierName: String get() = entity.supplierName
    val notes: String get() = entity.notes
    val needsImmediateOrder: Boolean
        get() = health != StockHealth.HEALTHY && (currentStock + pendingOrderQty) < minThreshold
}

data class DashboardSummary(
    val totalItems: Int = 0,
    val outOfStockCount: Int = 0,
    val belowThresholdCount: Int = 0,
    val healthyCount: Int = 0,
    val openOrdersCount: Int = 0,
    val unOrderedLowStockCount: Int = 0,
    val todayInboundCount: Int = 0,
    val todayOutboundCount: Int = 0
)

class InventoryRepository(private val dao: InventoryDao) {

    val purchaseOrdersFlow: Flow<List<PurchaseOrderWithLines>> = dao.observePurchaseOrders()

    val movementsFlow: Flow<List<StockMovementEntity>> = dao.observeStockMovements()

    val inventoryItemsFlow: Flow<List<FoodInventoryItem>> = combine(
        dao.observeFoodItems(),
        dao.observePurchaseOrders()
    ) { items, orders ->
        val pendingMap = mutableMapOf<Long, Double>()
        orders.forEach { po ->
            val status = PurchaseOrderStatus.fromRaw(po.order.status)
            if (status == PurchaseOrderStatus.PENDING || status == PurchaseOrderStatus.PARTIAL) {
                po.lines.forEach { line ->
                    val remaining = max(0.0, line.orderedQty - line.receivedQty)
                    if (remaining > 0.0) {
                        pendingMap[line.foodItemId] = (pendingMap[line.foodItemId] ?: 0.0) + remaining
                    }
                }
            }
        }

        items.map { item ->
            val pending = pendingMap[item.id] ?: 0.0
            val health = when {
                item.currentStock <= 0.0001 -> StockHealth.OUT_OF_STOCK
                item.currentStock < item.minThreshold -> StockHealth.BELOW_THRESHOLD
                else -> StockHealth.HEALTHY
            }
            val effectiveTarget = max(item.targetStock, item.minThreshold * 2.0).coerceAtLeast(1.0)
            val suggested = max(0.0, effectiveTarget - item.currentStock - pending)
            val ratio = if (item.minThreshold > 0.0) {
                (item.currentStock / item.minThreshold).toFloat().coerceIn(0f, 1.5f)
            } else {
                if (item.currentStock > 0.0) 1f else 0f
            }
            FoodInventoryItem(
                entity = item,
                pendingOrderQty = pending,
                health = health,
                suggestedReorderQty = suggested,
                thresholdRatio = ratio
            )
        }
    }

    suspend fun saveFoodItem(
        id: Long?,
        name: String,
        category: FoodCategory,
        unit: String,
        currentStock: Double,
        minThreshold: Double,
        targetStock: Double,
        supplierName: String,
        notes: String
    ): Result<Unit> = runCatchingSafe {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Vui lòng nhập tên thực phẩm." }
        val cleanUnit = unit.trim().ifEmpty { "kg" }
        require(currentStock >= 0.0) { "Tồn kho ban đầu không thể âm." }
        require(minThreshold >= 0.0) { "Định mức tối thiểu không thể âm." }
        val normalizedTarget = if (targetStock >= minThreshold) targetStock else max(minThreshold * 2.0, currentStock)

        if (id == null || id == 0L) {
            val insertedId = dao.insertFoodItem(
                FoodItemEntity(
                    name = cleanName,
                    category = category.name,
                    unit = cleanUnit,
                    currentStock = currentStock,
                    minThreshold = minThreshold,
                    targetStock = normalizedTarget,
                    supplierName = supplierName.trim(),
                    notes = notes.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (currentStock > 0.0) {
                dao.insertStockMovement(
                    StockMovementEntity(
                        foodItemId = insertedId,
                        foodNameSnapshot = cleanName,
                        unitSnapshot = cleanUnit,
                        type = MovementType.INBOUND.name,
                        quantityDelta = currentStock,
                        stockAfter = currentStock,
                        referenceCode = "Khởi tạo kho",
                        note = "Tồn kho ban đầu khi thêm mặt hàng",
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        } else {
            val existing = dao.getFoodItemById(id) ?: error("Không tìm thấy mặt hàng.")
            dao.updateFoodItem(
                existing.copy(
                    name = cleanName,
                    category = category.name,
                    unit = cleanUnit,
                    minThreshold = minThreshold,
                    targetStock = normalizedTarget,
                    supplierName = supplierName.trim(),
                    notes = notes.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteFoodItem(id: Long): Result<Unit> = runCatchingSafe {
        dao.deleteFoodItemById(id)
    }

    suspend fun createPurchaseOrder(
        supplierName: String,
        note: String,
        expectedDaysOffset: Int,
        lines: List<OrderLineInput>
    ): Result<Long> = runCatchingSafe {
        val validLines = lines.filter { it.orderedQty > 0.0001 }
        require(validLines.isNotEmpty()) { "Vui lòng chọn ít nhất 1 mặt hàng với số lượng > 0." }
        val expectedAt = System.currentTimeMillis() + expectedDaysOffset.coerceAtLeast(0) * 86_400_000L
        dao.createPurchaseOrderWithLines(
            supplierName = supplierName.trim(),
            note = note.trim(),
            expectedAt = expectedAt,
            lines = validLines
        )
    }

    suspend fun receiveOrderLines(
        orderId: Long,
        receivedAdditions: Map<Long, Double>,
        note: String
    ): Result<Unit> = runCatchingSafe {
        dao.receiveOrderLines(orderId, receivedAdditions, note.trim())
    }

    suspend fun cancelPurchaseOrder(orderId: Long): Result<Unit> = runCatchingSafe {
        dao.cancelPurchaseOrder(orderId)
    }

    suspend fun issueStockBatch(
        requests: List<IssueLineRequest>,
        movementType: MovementType,
        destination: String,
        note: String
    ): Result<Unit> = runCatchingSafe {
        val valid = requests.filter { it.quantity > 0.0001 }
        require(valid.isNotEmpty()) { "Vui lòng nhập số lượng xuất cho ít nhất 1 mặt hàng." }
        dao.issueStockBatch(valid, movementType, destination.trim(), note.trim())
    }

    suspend fun directStockIn(
        foodItemId: Long,
        quantity: Double,
        reference: String,
        note: String
    ): Result<Unit> = runCatchingSafe {
        dao.directStockIn(foodItemId, quantity, reference.trim(), note.trim())
    }

    suspend fun adjustStockCount(
        foodItemId: Long,
        actualStock: Double,
        note: String
    ): Result<Unit> = runCatchingSafe {
        dao.adjustStockCount(foodItemId, actualStock, note.trim())
    }

    suspend fun seedSampleKitchenData(): Result<Unit> = runCatchingSafe {
        dao.seedSampleKitchenData()
    }

    private inline fun <T> runCatchingSafe(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

fun formatQty(value: Double): String {
    val symbols = DecimalFormatSymbols(Locale.US)
    val df = DecimalFormat("#.##", symbols)
    return df.format(value)
}

fun formatDateTime(millis: Long): String {
    val sdf = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}

fun formatDateOnly(millis: Long): String {
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    return sdf.format(Date(millis))
}
