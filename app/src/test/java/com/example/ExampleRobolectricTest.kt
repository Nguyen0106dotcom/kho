package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.FoodCategory
import com.example.data.local.IssueLineRequest
import com.example.data.local.MovementType
import com.example.data.local.OrderLineInput
import com.example.data.local.PurchaseOrderStatus
import com.example.data.repository.InventoryRepository
import com.example.data.repository.StockHealth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: InventoryRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = InventoryRepository(db.inventoryDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read app_name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Kho Thực Phẩm", appName)
    }

    @Test
    fun `closed loop order receive issue and minimum threshold detection`() = runTest {
        // 1. Add item with initial stock below minThreshold (2.0 < 5.0)
        repo.saveFoodItem(
            id = null,
            name = "Thịt bò thăn",
            category = FoodCategory.MEAT_SEAFOOD,
            unit = "kg",
            currentStock = 2.0,
            minThreshold = 5.0,
            targetStock = 12.0,
            supplierName = "An Việt",
            notes = ""
        ).getOrThrow()

        var items = repo.inventoryItemsFlow.first()
        assertEquals(1, items.size)
        var beef = items.first()
        assertEquals(StockHealth.BELOW_THRESHOLD, beef.health)
        assertEquals(10.0, beef.suggestedReorderQty, 0.01)

        // 2. Place purchase order for 10 kg
        val poId = repo.createPurchaseOrder(
            supplierName = "An Việt",
            note = "Đơn bổ sung",
            expectedDaysOffset = 1,
            lines = listOf(OrderLineInput(beef.id, beef.name, beef.unit, 10.0))
        ).getOrThrow()

        items = repo.inventoryItemsFlow.first()
        beef = items.first()
        assertEquals(10.0, beef.pendingOrderQty, 0.01)
        assertEquals(0.0, beef.suggestedReorderQty, 0.01)

        // 3. Receive partial (4 kg) -> stock becomes 6.0 (>= 5.0 threshold)
        val po = repo.purchaseOrdersFlow.first().first { it.order.id == poId }
        val lineId = po.lines.first().id
        repo.receiveOrderLines(poId, mapOf(lineId to 4.0), "Giao đợt 1").getOrThrow()

        items = repo.inventoryItemsFlow.first()
        beef = items.first()
        assertEquals(6.0, beef.currentStock, 0.01)
        assertEquals(StockHealth.HEALTHY, beef.health)
        assertEquals(6.0, beef.pendingOrderQty, 0.01)
        val poAfterPartial = repo.purchaseOrdersFlow.first().first { it.order.id == poId }
        assertEquals(PurchaseOrderStatus.PARTIAL.name, poAfterPartial.order.status)

        // 4. Receive remaining 6 kg -> PO COMPLETED, stock becomes 12.0
        repo.receiveOrderLines(poId, mapOf(lineId to 6.0), "Giao đợt 2").getOrThrow()
        val poAfterDone = repo.purchaseOrdersFlow.first().first { it.order.id == poId }
        assertEquals(PurchaseOrderStatus.COMPLETED.name, poAfterDone.order.status)

        // 5. Issue 9 kg for kitchen use -> stock drops to 3.0 (< 5.0 threshold -> triggers reorder alert!)
        repo.issueStockBatch(
            requests = listOf(IssueLineRequest(beef.id, 9.0)),
            movementType = MovementType.OUTBOUND,
            destination = "Bếp chính",
            note = "Ca tối"
        ).getOrThrow()

        items = repo.inventoryItemsFlow.first()
        beef = items.first()
        assertEquals(3.0, beef.currentStock, 0.01)
        assertEquals(StockHealth.BELOW_THRESHOLD, beef.health)
        assertTrue(beef.needsImmediateOrder)
        assertEquals(9.0, beef.suggestedReorderQty, 0.01)

        // Verify over-issuing fails safely
        val overIssue = repo.issueStockBatch(
            requests = listOf(IssueLineRequest(beef.id, 10.0)),
            movementType = MovementType.OUTBOUND,
            destination = "Bếp chính",
            note = ""
        )
        assertTrue(overIssue.isFailure)
    }
}
