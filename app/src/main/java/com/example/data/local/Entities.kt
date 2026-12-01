package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class FoodCategory(val label: String) {
    MEAT_SEAFOOD("Thịt & Hải sản"),
    VEGETABLES("Rau củ quả"),
    DRY_GOODS("Đồ khô & Gia vị"),
    DAIRY_EGGS("Sữa & Trứng"),
    BEVERAGES("Đồ uống"),
    FROZEN("Đồ đông lạnh"),
    OTHER("Khác");

    companion object {
        fun fromRaw(raw: String): FoodCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class PurchaseOrderStatus(val label: String) {
    PENDING("Chờ nhận hàng"),
    PARTIAL("Nhận một phần"),
    COMPLETED("Đã nhận đủ"),
    CANCELLED("Đã huỷ");

    companion object {
        fun fromRaw(raw: String): PurchaseOrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class MovementType(val label: String) {
    INBOUND("Nhập kho"),
    OUTBOUND("Xuất sử dụng"),
    WASTE("Hao hụt / Hỏng"),
    ADJUSTMENT("Kiểm kê điều chỉnh");

    companion object {
        fun fromRaw(raw: String): MovementType =
            entries.firstOrNull { it.name == raw } ?: ADJUSTMENT
    }
}

@Entity(tableName = "food_items")
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String = FoodCategory.OTHER.name,
    val unit: String = "kg",
    val currentStock: Double = 0.0,
    val minThreshold: Double = 5.0,
    val targetStock: Double = 10.0,
    val supplierName: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "purchase_orders")
data class PurchaseOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val orderCode: String,
    val supplierName: String,
    val status: String = PurchaseOrderStatus.PENDING.name,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val expectedAt: Long = System.currentTimeMillis() + 86_400_000L,
    val completedAt: Long? = null
)

@Entity(
    tableName = "purchase_order_lines",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseOrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("orderId"), Index("foodItemId")]
)
data class PurchaseOrderLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val orderId: Long,
    val foodItemId: Long,
    val foodNameSnapshot: String,
    val unitSnapshot: String,
    val orderedQty: Double,
    val receivedQty: Double = 0.0
)

data class PurchaseOrderWithLines(
    @Embedded val order: PurchaseOrderEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "orderId"
    )
    val lines: List<PurchaseOrderLineEntity>
)

@Entity(
    tableName = "stock_movements",
    foreignKeys = [
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("foodItemId"), Index("timestamp")]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val foodItemId: Long,
    val foodNameSnapshot: String,
    val unitSnapshot: String,
    val type: String,
    val quantityDelta: Double,
    val stockAfter: Double,
    val referenceCode: String = "",
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
