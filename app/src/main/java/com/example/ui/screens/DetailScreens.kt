package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.MovementType
import com.example.data.local.PurchaseOrderStatus
import com.example.data.local.PurchaseOrderWithLines
import com.example.data.local.StockMovementEntity
import com.example.data.repository.FoodInventoryItem
import com.example.data.repository.formatDateOnly
import com.example.data.repository.formatDateTime
import com.example.data.repository.formatQty
import com.example.ui.components.MovementTypeBadge
import com.example.ui.components.OrderStatusBadge
import com.example.ui.components.StockHealthBadge
import com.example.ui.components.ThresholdProgressBar
import kotlin.math.abs
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodItemDetailScreen(
    item: FoodInventoryItem,
    itemMovements: List<StockMovementEntity>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onIssue: () -> Unit,
    onOrderMore: () -> Unit,
    onAdjustStock: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Chi tiết mặt hàng", maxLines = 1) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("food_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("food_detail_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Chỉnh sửa")
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("food_detail_delete_button")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Xoá mặt hàng",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.category.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StockHealthBadge(health = item.health)
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        ThresholdProgressBar(item = item)
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MetricBox(
                                label = "Mức mục tiêu",
                                value = "${formatQty(item.targetStock)} ${item.unit}",
                                modifier = Modifier.weight(1f)
                            )
                            MetricBox(
                                label = "Gợi ý đặt thêm",
                                value = "${formatQty(item.suggestedReorderQty)} ${item.unit}",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (item.supplierName.isNotBlank() || item.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            if (item.supplierName.isNotBlank()) {
                                Text(
                                    text = "Nhà cung cấp: ${item.supplierName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (item.notes.isNotBlank()) {
                                Text(
                                    text = "Ghi chú: ${item.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onIssue,
                        enabled = item.currentStock > 0.0001,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_issue_button")
                    ) {
                        Icon(Icons.Default.Output, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Xuất sử dụng")
                    }
                    FilledTonalButton(
                        onClick = onOrderMore,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_order_button")
                    ) {
                        Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đặt hàng")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onAdjustStock,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("detail_adjust_button")
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nhập bổ sung / Kiểm kê thực tế")
                }
            }

            item {
                Text(
                    text = "Lịch sử xuất nhập (${itemMovements.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (itemMovements.isEmpty()) {
                item {
                    Text(
                        text = "Chưa có giao dịch xuất nhập nào cho mặt hàng này.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(itemMovements, key = { it.id }) { mv ->
                    val type = MovementType.fromRaw(mv.type)
                    val isPositive = mv.quantityDelta >= 0.0
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MovementTypeBadge(type = type)
                                    Text(
                                        text = formatDateTime(mv.timestamp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (mv.referenceCode.isNotBlank() || mv.note.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = listOf(mv.referenceCode, mv.note).filter { it.isNotBlank() }.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${if (isPositive) "+" else "-"}${formatQty(abs(mv.quantityDelta))} ${mv.unitSnapshot}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Tồn: ${formatQty(mv.stockAfter)} ${mv.unitSnapshot}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Xoá mặt hàng?") },
            text = { Text("Bạn chắc chắn muốn xoá \"${item.name}\" cùng lịch sử liên quan khỏi kho?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text("Xoá")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Huỷ")
                }
            }
        )
    }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseOrderDetailScreen(
    po: PurchaseOrderWithLines,
    onBack: () -> Unit,
    onReceiveLines: (Map<Long, Double>, String) -> Unit,
    onCancelOrder: () -> Unit
) {
    BackHandler(onBack = onBack)
    val status = PurchaseOrderStatus.fromRaw(po.order.status)
    val canReceive = status == PurchaseOrderStatus.PENDING || status == PurchaseOrderStatus.PARTIAL

    val qtyInputs = remember(po.order.id, po.lines) {
        mutableStateMapOf<Long, String>().apply {
            po.lines.forEach { line ->
                val remaining = max(0.0, line.orderedQty - line.receivedQty)
                put(line.id, if (remaining > 0.0001) formatQty(remaining) else "0")
            }
        }
    }
    var receiveNote by remember { mutableStateOf("") }
    var showCancelConfirm by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Đơn hàng ${po.order.orderCode}") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("po_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                actions = {
                    if (canReceive) {
                        IconButton(
                            onClick = { showCancelConfirm = true },
                            modifier = Modifier.testTag("po_detail_cancel_button")
                        ) {
                            Icon(
                                Icons.Default.Cancel,
                                contentDescription = "Huỷ đơn hàng",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = po.order.supplierName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OrderStatusBadge(status = status)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Ngày đặt: ${formatDateOnly(po.order.createdAt)} • Dự kiến giao: ${formatDateOnly(po.order.expectedAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (po.order.note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Ghi chú: ${po.order.note}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (canReceive) "Nhập số lượng thực nhận vào kho" else "Chi tiết hàng hoá đã đặt",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (canReceive) {
                        TextButton(
                            onClick = {
                                po.lines.forEach { line ->
                                    val rem = max(0.0, line.orderedQty - line.receivedQty)
                                    qtyInputs[line.id] = formatQty(rem)
                                }
                            }
                        ) {
                            Text("Điền nhận đủ")
                        }
                    }
                }
            }

            items(po.lines, key = { it.id }) { line ->
                val remaining = max(0.0, line.orderedQty - line.receivedQty)
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = line.foodNameSnapshot,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Đặt: ${formatQty(line.orderedQty)} ${line.unitSnapshot} • Đã nhận: ${formatQty(line.receivedQty)} ${line.unitSnapshot}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (remaining <= 0.0001) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Đã nhận đủ",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (canReceive && remaining > 0.0001) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = qtyInputs[line.id] ?: "",
                                onValueChange = { qtyInputs[line.id] = it },
                                label = { Text("Nhận đợt này (${line.unitSnapshot})") },
                                supportingText = { Text("Còn thiếu theo đơn: ${formatQty(remaining)} ${line.unitSnapshot}") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("receive_qty_input_${line.id}")
                            )
                        }
                    }
                }
            }

            if (canReceive) {
                item {
                    OutlinedTextField(
                        value = receiveNote,
                        onValueChange = { receiveNote = it },
                        label = { Text("Ghi chú nhận hàng (tuỳ chọn)") },
                        placeholder = { Text("VD: Hàng tươi đạt chuẩn, giao buổi sáng") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receive_note_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val parsed = po.lines.associate { line ->
                                val raw = qtyInputs[line.id]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                                line.id to max(0.0, raw)
                            }
                            onReceiveLines(parsed, receiveNote)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_receive_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Xác nhận nhập hàng vào kho")
                    }
                }
            }
        }
    }

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Huỷ đơn đặt hàng?") },
            text = { Text("Đơn ${po.order.orderCode} sẽ chuyển sang trạng thái Đã huỷ.") },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelConfirm = false
                        onCancelOrder()
                    }
                ) {
                    Text("Xác nhận huỷ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) {
                    Text("Đóng")
                }
            }
        )
    }
}
