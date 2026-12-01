package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FoodCategory
import com.example.data.local.IssueLineRequest
import com.example.data.local.MovementType
import com.example.data.local.OrderLineInput
import com.example.data.repository.FoodInventoryItem
import com.example.data.repository.StockHealth
import com.example.data.repository.formatQty
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FoodItemEditorSheet(
    editingItem: FoodInventoryItem?,
    onDismiss: () -> Unit,
    onSave: (
        id: Long?,
        name: String,
        category: FoodCategory,
        unit: String,
        currentStock: Double,
        minThreshold: Double,
        targetStock: Double,
        supplierName: String,
        notes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(editingItem?.name ?: "") }
    var category by remember { mutableStateOf(editingItem?.category ?: FoodCategory.MEAT_SEAFOOD) }
    var unit by remember { mutableStateOf(editingItem?.unit ?: "kg") }
    var currentStock by remember { mutableStateOf(editingItem?.let { formatQty(it.currentStock) } ?: "0") }
    var minThreshold by remember { mutableStateOf(editingItem?.let { formatQty(it.minThreshold) } ?: "5") }
    var targetStock by remember { mutableStateOf(editingItem?.let { formatQty(it.targetStock) } ?: "10") }
    var supplier by remember { mutableStateOf(editingItem?.supplierName ?: "") }
    var notes by remember { mutableStateOf(editingItem?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val quickUnits = listOf("kg", "lít", "hộp", "chai", "gói", "bó", "quả")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingItem == null) "Thêm thực phẩm & định mức" else "Cập nhật định mức & thông tin",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorText = null },
                label = { Text("Tên thực phẩm *") },
                placeholder = { Text("VD: Thịt bò thăn, Rau cải ngọt...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("food_name_input")
            )

            Text(
                text = "Nhóm thực phẩm",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FoodCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            Text(
                text = "Đơn vị tính",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickUnits.forEach { u ->
                    FilterChip(
                        selected = unit == u,
                        onClick = { unit = u },
                        label = { Text(u) }
                    )
                }
            }
            OutlinedTextField(
                value = unit,
                onValueChange = { unit = it },
                label = { Text("Đơn vị tuỳ chỉnh") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (editingItem == null) {
                OutlinedTextField(
                    value = currentStock,
                    onValueChange = { currentStock = it; errorText = null },
                    label = { Text("Tồn kho ban đầu ($unit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("food_initial_stock_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = minThreshold,
                    onValueChange = { minThreshold = it; errorText = null },
                    label = { Text("Định mức tối thiểu *") },
                    supportingText = { Text("Dưới mức này sẽ báo gọi thêm") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("food_min_threshold_input")
                )
                OutlinedTextField(
                    value = targetStock,
                    onValueChange = { targetStock = it; errorText = null },
                    label = { Text("Mức chuẩn mục tiêu") },
                    supportingText = { Text("Dùng gợi ý số lượng đặt") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("food_target_stock_input")
                )
            }

            OutlinedTextField(
                value = supplier,
                onValueChange = { supplier = it },
                label = { Text("Nhà cung cấp mặc định") },
                placeholder = { Text("VD: Nông trại Xanh") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Ghi chú bảo quản") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Huỷ")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val stockNum = currentStock.replace(',', '.').toDoubleOrNull() ?: 0.0
                        val minNum = minThreshold.replace(',', '.').toDoubleOrNull()
                        val targetNum = targetStock.replace(',', '.').toDoubleOrNull()
                        when {
                            name.isBlank() -> errorText = "Vui lòng nhập tên thực phẩm."
                            minNum == null || minNum < 0.0 -> errorText = "Định mức tối thiểu không hợp lệ."
                            stockNum < 0.0 -> errorText = "Tồn kho ban đầu không thể âm."
                            else -> onSave(
                                editingItem?.id,
                                name,
                                category,
                                unit,
                                stockNum,
                                minNum,
                                targetNum ?: (minNum * 2.0),
                                supplier,
                                notes
                            )
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("save_food_button")
                ) {
                    Text(if (editingItem == null) "Lưu vào kho" else "Cập nhật")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePurchaseOrderSheet(
    items: List<FoodInventoryItem>,
    preselectLowStock: Boolean,
    singleItemId: Long?,
    onDismiss: () -> Unit,
    onCreateOrder: (supplier: String, note: String, expectedDays: Int, lines: List<OrderLineInput>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val selectedMap = remember(items, preselectLowStock, singleItemId) {
        mutableStateMapOf<Long, Boolean>().apply {
            items.forEach { item ->
                val isSelected = when {
                    singleItemId != null -> item.id == singleItemId
                    preselectLowStock -> item.needsImmediateOrder || item.health != StockHealth.HEALTHY
                    else -> false
                }
                put(item.id, isSelected)
            }
        }
    }
    val qtyMap = remember(items, preselectLowStock, singleItemId) {
        mutableStateMapOf<Long, String>().apply {
            items.forEach { item ->
                val defaultQty = when {
                    item.suggestedReorderQty > 0.0 -> item.suggestedReorderQty
                    item.minThreshold > 0.0 -> item.minThreshold
                    else -> 5.0
                }
                put(item.id, formatQty(defaultQty))
            }
        }
    }

    val initialSupplier = remember(items, singleItemId) {
        val targetItem = singleItemId?.let { id -> items.firstOrNull { it.id == id } }
        targetItem?.supplierName?.takeIf { it.isNotBlank() } ?: "Nhà cung cấp thực phẩm"
    }
    var supplier by remember { mutableStateOf(initialSupplier) }
    var note by remember { mutableStateOf(if (preselectLowStock) "Đặt bù hàng dưới định mức" else "") }
    var expectedDays by remember { mutableStateOf("1") }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Tạo đơn đặt hàng (Gọi thêm)",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = supplier,
                onValueChange = { supplier = it },
                label = { Text("Nhà cung cấp") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("po_supplier_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = expectedDays,
                    onValueChange = { expectedDays = it },
                    label = { Text("Dự kiến giao (ngày)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú đơn") },
                    singleLine = true,
                    modifier = Modifier.weight(1.5f)
                )
            }

            Text(
                text = "Chọn mặt hàng cần đặt",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            items.forEach { item ->
                val checked = selectedMap[item.id] == true
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (checked) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedMap[item.id] = it
                                    errorText = null
                                },
                                modifier = Modifier.testTag("po_select_item_${item.id}")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tồn: ${formatQty(item.currentStock)} / Tối thiểu: ${formatQty(item.minThreshold)} ${item.unit}" +
                                        if (item.pendingOrderQty > 0.0) " (Đang đặt: ${formatQty(item.pendingOrderQty)})" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.health != StockHealth.HEALTHY) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        if (checked) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = qtyMap[item.id] ?: "",
                                onValueChange = { qtyMap[item.id] = it; errorText = null },
                                label = { Text("Số lượng đặt (${item.unit})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("po_qty_input_${item.id}")
                            )
                        }
                    }
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text("Huỷ")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val lines = items.mapNotNull { item ->
                            if (selectedMap[item.id] == true) {
                                val qty = qtyMap[item.id]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                                if (qty > 0.0001) {
                                    OrderLineInput(
                                        foodItemId = item.id,
                                        foodNameSnapshot = item.name,
                                        unitSnapshot = item.unit,
                                        orderedQty = qty
                                    )
                                } else null
                            } else null
                        }
                        if (lines.isEmpty()) {
                            errorText = "Vui lòng chọn ít nhất 1 mặt hàng với số lượng > 0."
                        } else {
                            val days = expectedDays.toIntOrNull() ?: 1
                            onCreateOrder(supplier, note, days, lines)
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("confirm_create_order_button")
                ) {
                    Text("Tạo đơn đặt hàng")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueStockSheet(
    items: List<FoodInventoryItem>,
    preselectItemId: Long?,
    onDismiss: () -> Unit,
    onIssueStock: (requests: List<IssueLineRequest>, type: MovementType, destination: String, note: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val availableItems = remember(items) { items.filter { it.currentStock > 0.0001 } }

    var movementType by remember { mutableStateOf(MovementType.OUTBOUND) }
    var destination by remember { mutableStateOf("Bếp chính") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val qtyInputs = remember(availableItems, preselectItemId) {
        mutableStateMapOf<Long, String>().apply {
            if (preselectItemId != null) {
                val target = availableItems.firstOrNull { it.id == preselectItemId }
                if (target != null) {
                    put(target.id, formatQty(minOf(1.0, target.currentStock)))
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Xuất hàng ra sử dụng",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = movementType == MovementType.OUTBOUND,
                    onClick = { movementType = MovementType.OUTBOUND },
                    label = { Text("Xuất chế biến / sử dụng") }
                )
                FilterChip(
                    selected = movementType == MovementType.WASTE,
                    onClick = { movementType = MovementType.WASTE },
                    label = { Text("Hao hụt / Hỏng") }
                )
            }

            OutlinedTextField(
                value = destination,
                onValueChange = { destination = it },
                label = { Text("Bộ phận nhận / Ca làm") },
                placeholder = { Text("VD: Bếp chính, Ca sáng, Quầy pha chế") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("issue_destination_input")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú xuất kho (tuỳ chọn)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Nhập số lượng xuất cho từng món",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            availableItems.forEach { item ->
                val rawQty = qtyInputs[item.id] ?: ""
                val parsed = rawQty.replace(',', '.').toDoubleOrNull() ?: 0.0
                val remainingAfter = item.currentStock - parsed
                val willDropBelowMin = parsed > 0.0 && remainingAfter < item.minThreshold && remainingAfter >= 0.0

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Hiện tồn: ${formatQty(item.currentStock)} ${item.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = rawQty,
                            onValueChange = { qtyInputs[item.id] = it; errorText = null },
                            label = { Text("Số lượng xuất (${item.unit})") },
                            isError = parsed > item.currentStock + 0.0001,
                            supportingText = {
                                when {
                                    parsed > item.currentStock + 0.0001 ->
                                        Text("Vượt quá tồn kho hiện có!")
                                    willDropBelowMin ->
                                        Text("Sau xuất còn ${formatQty(remainingAfter)} ${item.unit} (dưới định mức ${formatQty(item.minThreshold)})")
                                    parsed > 0.0 ->
                                        Text("Sau xuất còn ${formatQty(max(0.0, remainingAfter))} ${item.unit}")
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("issue_qty_input_${item.id}")
                        )
                    }
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text("Huỷ")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val requests = availableItems.mapNotNull { item ->
                            val qty = qtyInputs[item.id]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                            if (qty > 0.0001) IssueLineRequest(item.id, qty) else null
                        }
                        val invalidItem = availableItems.firstOrNull { item ->
                            val qty = qtyInputs[item.id]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                            qty > item.currentStock + 0.0001
                        }
                        when {
                            invalidItem != null ->
                                errorText = "Số lượng xuất của \"${invalidItem.name}\" vượt quá tồn kho."
                            requests.isEmpty() ->
                                errorText = "Vui lòng nhập số lượng xuất cho ít nhất 1 mặt hàng."
                            else -> onIssueStock(requests, movementType, destination, note)
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("confirm_issue_stock_button")
                ) {
                    Text("Xác nhận xuất kho")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustOrDirectInSheet(
    item: FoodInventoryItem,
    onDismiss: () -> Unit,
    onDirectIn: (qty: Double, reference: String, note: String) -> Unit,
    onAdjustCount: (actualStock: Double, note: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isDirectIn by remember { mutableStateOf(true) }
    var quantityText by remember { mutableStateOf(if (isDirectIn) "" else formatQty(item.currentStock)) }
    var referenceText by remember { mutableStateOf("Mua bổ sung ngoài") }
    var noteText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Tồn hiện tại: ${formatQty(item.currentStock)} ${item.unit} • Định mức: ${formatQty(item.minThreshold)} ${item.unit}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = isDirectIn,
                    onClick = {
                        isDirectIn = true
                        quantityText = ""
                        errorText = null
                    },
                    label = { Text("Nhập thêm nhanh") }
                )
                FilterChip(
                    selected = !isDirectIn,
                    onClick = {
                        isDirectIn = false
                        quantityText = formatQty(item.currentStock)
                        errorText = null
                    },
                    label = { Text("Kiểm kê lại tồn") }
                )
            }

            OutlinedTextField(
                value = quantityText,
                onValueChange = { quantityText = it; errorText = null },
                label = {
                    Text(
                        if (isDirectIn) "Số lượng nhập thêm (${item.unit})"
                        else "Số lượng kiểm kê thực tế (${item.unit})"
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("adjust_qty_input")
            )

            if (isDirectIn) {
                OutlinedTextField(
                    value = referenceText,
                    onValueChange = { referenceText = it },
                    label = { Text("Nguồn nhập") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Ghi chú") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text("Huỷ")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val value = quantityText.replace(',', '.').toDoubleOrNull()
                        if (value == null || (isDirectIn && value <= 0.0) || (!isDirectIn && value < 0.0)) {
                            errorText = if (isDirectIn) "Số lượng nhập phải lớn hơn 0." else "Tồn thực tế không hợp lệ."
                        } else if (isDirectIn) {
                            onDirectIn(value, referenceText, noteText)
                        } else {
                            onAdjustCount(value, noteText)
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_adjust_button")
                ) {
                    Text(if (isDirectIn) "Xác nhận nhập kho" else "Lưu kết quả kiểm kê")
                }
            }
        }
    }
}
