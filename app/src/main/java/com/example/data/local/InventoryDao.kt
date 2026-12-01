package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs

data class IssueLineRequest(
    val foodItemId: Long,
    val quantity: Double
)

data class OrderLineInput(
    val foodItemId: Long,
    val foodNameSnapshot: String,
    val unitSnapshot: String,
    val orderedQty: Double
)

@Dao
interface InventoryDao {

    @Query("SELECT * FROM food_items ORDER BY (currentStock < minThreshold) DESC, currentStock ASC, name ASC")
    fun observeFoodItems(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items WHERE id = :id")
    suspend fun getFoodItemById(id: Long): FoodItemEntity?

    @Transaction
    @Query("SELECT * FROM purchase_orders ORDER BY createdAt DESC")
    fun observePurchaseOrders(): Flow<List<PurchaseOrderWithLines>>

    @Transaction
    @Query("SELECT * FROM purchase_orders WHERE id = :orderId")
    suspend fun getPurchaseOrderWithLines(orderId: Long): PurchaseOrderWithLines?

    @Query("SELECT * FROM stock_movements ORDER BY timestamp DESC LIMIT 200")
    fun observeStockMovements(): Flow<List<StockMovementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodItem(item: FoodItemEntity): Long

    @Update
    suspend fun updateFoodItem(item: FoodItemEntity)

    @Query("DELETE FROM food_items WHERE id = :id")
    suspend fun deleteFoodItemById(id: Long)

    @Insert
    suspend fun insertPurchaseOrder(order: PurchaseOrderEntity): Long

    @Update
    suspend fun updatePurchaseOrder(order: PurchaseOrderEntity)

    @Insert
    suspend fun insertPurchaseOrderLines(lines: List<PurchaseOrderLineEntity>)

    @Update
    suspend fun updatePurchaseOrderLine(line: PurchaseOrderLineEntity)

    @Insert
    suspend fun insertStockMovement(movement: StockMovementEntity)

    @Query("SELECT COUNT(*) FROM purchase_orders")
    suspend fun countPurchaseOrders(): Int

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun countFoodItems(): Int

    @Transaction
    suspend fun createPurchaseOrderWithLines(
        supplierName: String,
        note: String,
        expectedAt: Long,
        lines: List<OrderLineInput>
    ): Long {
        val nextNum = countPurchaseOrders() + 1
        val orderCode = "DH-${nextNum.toString().padStart(3, '0')}"
        val now = System.currentTimeMillis()
        val orderId = insertPurchaseOrder(
            PurchaseOrderEntity(
                orderCode = orderCode,
                supplierName = supplierName.ifBlank { "Nhà cung cấp chung" },
                status = PurchaseOrderStatus.PENDING.name,
                note = note,
                createdAt = now,
                expectedAt = expectedAt
            )
        )
        val entities = lines.map { line ->
            PurchaseOrderLineEntity(
                orderId = orderId,
                foodItemId = line.foodItemId,
                foodNameSnapshot = line.foodNameSnapshot,
                unitSnapshot = line.unitSnapshot,
                orderedQty = line.orderedQty,
                receivedQty = 0.0
            )
        }
        insertPurchaseOrderLines(entities)
        return orderId
    }

    @Transaction
    suspend fun receiveOrderLines(
        orderId: Long,
        receivedAdditions: Map<Long, Double>,
        note: String
    ) {
        val poWithLines = getPurchaseOrderWithLines(orderId)
            ?: error("Không tìm thấy đơn đặt hàng.")
        val order = poWithLines.order
        val currentStatus = PurchaseOrderStatus.fromRaw(order.status)
        if (currentStatus == PurchaseOrderStatus.COMPLETED || currentStatus == PurchaseOrderStatus.CANCELLED) {
            error("Đơn hàng này đã hoàn tất hoặc đã huỷ.")
        }

        val now = System.currentTimeMillis()
        var anyReceivedNow = false
        val updatedLines = poWithLines.lines.map { line ->
            val addQty = receivedAdditions[line.id] ?: 0.0
            if (addQty > 0.0001) {
                anyReceivedNow = true
                val newReceivedTotal = line.receivedQty + addQty
                val updatedLine = line.copy(receivedQty = newReceivedTotal)
                updatePurchaseOrderLine(updatedLine)

                val foodItem = getFoodItemById(line.foodItemId)
                if (foodItem != null) {
                    val newStock = foodItem.currentStock + addQty
                    updateFoodItem(
                        foodItem.copy(
                            currentStock = newStock,
                            updatedAt = now
                        )
                    )
                    insertStockMovement(
                        StockMovementEntity(
                            foodItemId = foodItem.id,
                            foodNameSnapshot = foodItem.name,
                            unitSnapshot = foodItem.unit,
                            type = MovementType.INBOUND.name,
                            quantityDelta = addQty,
                            stockAfter = newStock,
                            referenceCode = order.orderCode,
                            note = note.ifBlank { "Nhận hàng từ ${order.supplierName}" },
                            timestamp = now
                        )
                    )
                }
                updatedLine
            } else {
                line
            }
        }

        require(anyReceivedNow) { "Vui lòng nhập số lượng nhận lớn hơn 0." }

        val allCompleted = updatedLines.all { it.receivedQty + 0.0001 >= it.orderedQty }
        val newStatus = if (allCompleted) PurchaseOrderStatus.COMPLETED else PurchaseOrderStatus.PARTIAL
        updatePurchaseOrder(
            order.copy(
                status = newStatus.name,
                completedAt = if (allCompleted) now else null
            )
        )
    }

    @Transaction
    suspend fun cancelPurchaseOrder(orderId: Long) {
        val po = getPurchaseOrderWithLines(orderId)?.order ?: return
        val status = PurchaseOrderStatus.fromRaw(po.status)
        if (status == PurchaseOrderStatus.PENDING || status == PurchaseOrderStatus.PARTIAL) {
            updatePurchaseOrder(po.copy(status = PurchaseOrderStatus.CANCELLED.name))
        }
    }

    @Transaction
    suspend fun issueStockBatch(
        requests: List<IssueLineRequest>,
        movementType: MovementType,
        destination: String,
        note: String
    ) {
        require(movementType == MovementType.OUTBOUND || movementType == MovementType.WASTE) {
            "Loại xuất kho không hợp lệ."
        }
        val now = System.currentTimeMillis()
        for (req in requests) {
            if (req.quantity <= 0.0001) continue
            val item = getFoodItemById(req.foodItemId)
                ?: error("Mặt hàng không còn tồn tại.")
            if (item.currentStock + 0.0001 < req.quantity) {
                error("Không đủ tồn kho cho \"${item.name}\" (hiện còn ${item.currentStock} ${item.unit}).")
            }
            val newStock = (item.currentStock - req.quantity).coerceAtLeast(0.0)
            updateFoodItem(item.copy(currentStock = newStock, updatedAt = now))
            insertStockMovement(
                StockMovementEntity(
                    foodItemId = item.id,
                    foodNameSnapshot = item.name,
                    unitSnapshot = item.unit,
                    type = movementType.name,
                    quantityDelta = -req.quantity,
                    stockAfter = newStock,
                    referenceCode = destination.ifBlank { "Bếp chính" },
                    note = note.ifBlank { movementType.label },
                    timestamp = now
                )
            )
        }
    }

    @Transaction
    suspend fun directStockIn(
        foodItemId: Long,
        quantity: Double,
        reference: String,
        note: String
    ) {
        require(quantity > 0.0) { "Số lượng nhập phải lớn hơn 0." }
        val item = getFoodItemById(foodItemId) ?: error("Không tìm thấy mặt hàng.")
        val now = System.currentTimeMillis()
        val newStock = item.currentStock + quantity
        updateFoodItem(item.copy(currentStock = newStock, updatedAt = now))
        insertStockMovement(
            StockMovementEntity(
                foodItemId = item.id,
                foodNameSnapshot = item.name,
                unitSnapshot = item.unit,
                type = MovementType.INBOUND.name,
                quantityDelta = quantity,
                stockAfter = newStock,
                referenceCode = reference.ifBlank { "Nhập bổ sung" },
                note = note.ifBlank { "Nhập trực tiếp vào kho" },
                timestamp = now
            )
        )
    }

    @Transaction
    suspend fun adjustStockCount(
        foodItemId: Long,
        actualStock: Double,
        note: String
    ) {
        require(actualStock >= 0.0) { "Tồn thực tế không thể âm." }
        val item = getFoodItemById(foodItemId) ?: error("Không tìm thấy mặt hàng.")
        val delta = actualStock - item.currentStock
        if (abs(delta) < 0.0001) return
        val now = System.currentTimeMillis()
        updateFoodItem(item.copy(currentStock = actualStock, updatedAt = now))
        insertStockMovement(
            StockMovementEntity(
                foodItemId = item.id,
                foodNameSnapshot = item.name,
                unitSnapshot = item.unit,
                type = MovementType.ADJUSTMENT.name,
                quantityDelta = delta,
                stockAfter = actualStock,
                referenceCode = "Kiểm kê kho",
                note = note.ifBlank { "Điều chỉnh tồn theo kiểm kê thực tế" },
                timestamp = now
            )
        )
    }

    @Transaction
    suspend fun seedSampleKitchenData() {
        if (countFoodItems() > 0) return
        val now = System.currentTimeMillis()
        val beefId = insertFoodItem(
            FoodItemEntity(
                name = "Thịt bò thăn nội",
                category = FoodCategory.MEAT_SEAFOOD.name,
                unit = "kg",
                currentStock = 2.5,
                minThreshold = 6.0,
                targetStock = 14.0,
                supplierName = "Thực phẩm An Việt",
                notes = "Bảo quản mát 0–4°C",
                updatedAt = now
            )
        )
        val salmonId = insertFoodItem(
            FoodItemEntity(
                name = "Cá hồi phi lê",
                category = FoodCategory.MEAT_SEAFOOD.name,
                unit = "kg",
                currentStock = 0.0,
                minThreshold = 4.0,
                targetStock = 10.0,
                supplierName = "Hải sản Biển Đông",
                notes = "Nhập tươi mỗi 2 ngày",
                updatedAt = now
            )
        )
        val bokChoyId = insertFoodItem(
            FoodItemEntity(
                name = "Rau cải ngọt hữu cơ",
                category = FoodCategory.VEGETABLES.name,
                unit = "kg",
                currentStock = 3.0,
                minThreshold = 5.0,
                targetStock = 12.0,
                supplierName = "Nông trại Đà Lạt",
                notes = "Ưu tiên xuất FIFO",
                updatedAt = now
            )
        )
        val riceId = insertFoodItem(
            FoodItemEntity(
                name = "Gạo ST25 thơm",
                category = FoodCategory.DRY_GOODS.name,
                unit = "kg",
                currentStock = 38.0,
                minThreshold = 20.0,
                targetStock = 50.0,
                supplierName = "Gạo Phương Nam",
                notes = "Kệ khô tầng 1",
                updatedAt = now
            )
        )
        val milkId = insertFoodItem(
            FoodItemEntity(
                name = "Sữa tươi thanh trùng",
                category = FoodCategory.DAIRY_EGGS.name,
                unit = "lít",
                currentStock = 14.0,
                minThreshold = 10.0,
                targetStock = 24.0,
                supplierName = "Nông trại Ba Vì",
                notes = "Hạn dùng ngắn 7 ngày",
                updatedAt = now
            )
        )
        val oilId = insertFoodItem(
            FoodItemEntity(
                name = "Dầu ăn hướng dương",
                category = FoodCategory.DRY_GOODS.name,
                unit = "lít",
                currentStock = 4.0,
                minThreshold = 8.0,
                targetStock = 20.0,
                supplierName = "Đại lý Gia vị Minh Anh",
                notes = "Can 5 lít",
                updatedAt = now
            )
        )

        // Open purchase order for Thịt bò thăn nội (demonstrates in-transit tracking)
        val po1Id = insertPurchaseOrder(
            PurchaseOrderEntity(
                orderCode = "DH-001",
                supplierName = "Thực phẩm An Việt",
                status = PurchaseOrderStatus.PENDING.name,
                note = "Bổ sung định mức cuối tuần",
                createdAt = now - 3_600_000L,
                expectedAt = now + 43_200_000L
            )
        )
        insertPurchaseOrderLines(
            listOf(
                PurchaseOrderLineEntity(
                    orderId = po1Id,
                    foodItemId = beefId,
                    foodNameSnapshot = "Thịt bò thăn nội",
                    unitSnapshot = "kg",
                    orderedQty = 10.0,
                    receivedQty = 0.0
                )
            )
        )

        // Completed historical PO + movements so ledger tells the full closed-loop story
        val po0Id = insertPurchaseOrder(
            PurchaseOrderEntity(
                orderCode = "DH-000",
                supplierName = "Gạo Phương Nam",
                status = PurchaseOrderStatus.COMPLETED.name,
                note = "Nhập định kỳ đầu tuần",
                createdAt = now - 172_800_000L,
                expectedAt = now - 86_400_000L,
                completedAt = now - 86_400_000L
            )
        )
        insertPurchaseOrderLines(
            listOf(
                PurchaseOrderLineEntity(
                    orderId = po0Id,
                    foodItemId = riceId,
                    foodNameSnapshot = "Gạo ST25 thơm",
                    unitSnapshot = "kg",
                    orderedQty = 50.0,
                    receivedQty = 50.0
                )
            )
        )

        insertStockMovement(
            StockMovementEntity(
                foodItemId = riceId,
                foodNameSnapshot = "Gạo ST25 thơm",
                unitSnapshot = "kg",
                type = MovementType.INBOUND.name,
                quantityDelta = 50.0,
                stockAfter = 50.0,
                referenceCode = "DH-000",
                note = "Nhận đủ theo đơn DH-000",
                timestamp = now - 86_400_000L
            )
        )
        insertStockMovement(
            StockMovementEntity(
                foodItemId = riceId,
                foodNameSnapshot = "Gạo ST25 thơm",
                unitSnapshot = "kg",
                type = MovementType.OUTBOUND.name,
                quantityDelta = -12.0,
                stockAfter = 38.0,
                referenceCode = "Bếp chính",
                note = "Xuất nấu ăn ca trưa & tối",
                timestamp = now - 21_600_000L
            )
        )
        insertStockMovement(
            StockMovementEntity(
                foodItemId = bokChoyId,
                foodNameSnapshot = "Rau cải ngọt hữu cơ",
                unitSnapshot = "kg",
                type = MovementType.OUTBOUND.name,
                quantityDelta = -4.5,
                stockAfter = 3.0,
                referenceCode = "Bếp salad & xào",
                note = "Xuất chế biến trong ngày",
                timestamp = now - 7_200_000L
            )
        )
        insertStockMovement(
            StockMovementEntity(
                foodItemId = salmonId,
                foodNameSnapshot = "Cá hồi phi lê",
                unitSnapshot = "kg",
                type = MovementType.OUTBOUND.name,
                quantityDelta = -3.0,
                stockAfter = 0.0,
                referenceCode = "Bếp Á - Âu",
                note = "Xuất hết lô cũ",
                timestamp = now - 5_400_000L
            )
        )
        insertStockMovement(
            StockMovementEntity(
                foodItemId = oilId,
                foodNameSnapshot = "Dầu ăn hướng dương",
                unitSnapshot = "lít",
                type = MovementType.OUTBOUND.name,
                quantityDelta = -5.0,
                stockAfter = 4.0,
                referenceCode = "Bếp chiên xào",
                note = "Xuất sử dụng khu bếp nóng",
                timestamp = now - 3_000_000L
            )
        )
        insertStockMovement(
            StockMovementEntity(
                foodItemId = milkId,
                foodNameSnapshot = "Sữa tươi thanh trùng",
                unitSnapshot = "lít",
                type = MovementType.INBOUND.name,
                quantityDelta = 14.0,
                stockAfter = 14.0,
                referenceCode = "Nhập trực tiếp",
                note = "Lô sáng sớm giao tại cửa kho",
                timestamp = now - 1_800_000L
            )
        )
    }
}
